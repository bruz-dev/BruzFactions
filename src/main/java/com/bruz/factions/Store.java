package com.bruz.factions;

import com.bruz.factions.core.State;
import com.google.gson.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.io.IOException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

/** Atomic world-local storage. All access is on the server thread. */
public final class Store {
    static final Gson JSON=new Gson(); // compact snapshots reduce disk bytes and serialization overhead
    public static final class Config { public int claimLimit=128;  }
    final Path dir,file; public State state; public Config config; IntegrityRules integrity; boolean dirty;
    private final ExecutorService writer=Executors.newSingleThreadExecutor(r->{Thread t=new Thread(r,"BruzFactions-save");t.setDaemon(true);return t;});
    private Future<?> pending;
    Store(MinecraftServer server){dir=server.getWorldPath(LevelResource.ROOT).resolve("bruzfactions");file=dir.resolve("state.json");try{Files.createDirectories(dir);reloadConfig();state=Files.exists(file)?read(file):new State();if(!Files.exists(file))state.rebuild();}catch(Exception e){throw new IllegalStateException("BruzFactions could not load; refusing to start with empty protection data",e);}}
    static State read(Path path)throws IOException{JsonObject root=JsonParser.parseString(Files.readString(path)).getAsJsonObject();if(!root.has("schema")||root.get("schema").getAsInt()!=1||!root.has("factions")||!root.has("claims")||!root.has("players")||!root.has("audit"))throw new IOException("Invalid state schema");State s=JSON.fromJson(root,State.class);s.rebuild();return s;}
    public void reloadConfig() throws IOException {
        Path p = dir.resolve("config.json"), si = dir.resolve("integrity.json");
        Config c = Files.exists(p) ? JSON.fromJson(Files.readString(p), Config.class) : new Config();
        if (c == null || c.claimLimit < 0 || c.claimLimit > 100000)
            throw new IOException("Invalid claimLimit (0..100000)");
        var rules = Files.exists(si) ? JSON.fromJson(Files.readString(si), com.bruz.factions.core.RaidRules.class)
            : new com.bruz.factions.core.RaidRules();
        IntegrityRules next;
        try { next = new IntegrityRules(rules); }
        catch (RuntimeException ex) { throw new IOException("Invalid integrity.json", ex); }
        if (!Files.exists(p)) write(p, JSON.toJson(c));
        if (!Files.exists(si)) write(si, new GsonBuilder().setPrettyPrinting().create().toJson(rules));
        config = c;
        integrity = next;
    }
    static void write(Path p,String text)throws IOException{Files.createDirectories(p.getParent());Path tmp=Files.createTempFile(p.getParent(),".bruz-",".tmp");try{Files.writeString(tmp,text,StandardCharsets.UTF_8);try(var ch=java.nio.channels.FileChannel.open(tmp,StandardOpenOption.WRITE)){ch.force(true);}Files.move(tmp,p,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}finally{Files.deleteIfExists(tmp);}}
    public void dirty(){dirty=true;}
    private void awaitPending()throws IOException{
        if(pending==null)return;
        try{pending.get();pending=null;}
        catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException("Interrupted waiting for faction save",e);}
        catch(ExecutionException e){pending=null;dirty=true;throw new IOException("Faction snapshot write failed",e.getCause());}
    }
    /** Only immutable JSON leaves the server thread; at most one snapshot write is in flight. */
    public void savePeriodic()throws IOException{
        if(pending!=null){if(!pending.isDone())return;awaitPending();}
        if(!dirty&&Files.exists(file))return;
        String snapshot=JSON.toJson(state);
        pending=writer.submit(()->{write(file,snapshot);return null;});
        dirty=false;
    }
    /** World saves, backups, restores and shutdown drain older writes first. */
    public void save()throws IOException{
        awaitPending();
        if(dirty||!Files.exists(file)){write(file,JSON.toJson(state));dirty=false;}
    }
    public void close()throws IOException{try{try{awaitPending();}catch(IOException e){if(Thread.currentThread().isInterrupted())throw e;BruzFactions.LOGGER.warn("Retrying failed periodic save during shutdown",e);}save();}finally{writer.shutdown();}}
    public String backup()throws IOException{save();String n=Instant.now().toEpochMilli()+"-"+UUID.randomUUID().toString().substring(0,8)+".json";write(dir.resolve("backups").resolve(n),JSON.toJson(state));return n;}
    public List<String> backups()throws IOException{Path p=dir.resolve("backups");if(!Files.isDirectory(p))return List.of();try(var files=Files.list(p)){return files.filter(Files::isRegularFile).map(v->v.getFileName().toString()).sorted(Comparator.reverseOrder()).toList();}}
    /** Restore metadata only if anchor identities match; world blocks are never restored by this command. */
    public void restore(String n)throws IOException{if(!n.matches("[0-9]+-[a-f0-9]{8}\\.json"))throw new IOException("Invalid backup name");State next=read(dir.resolve("backups").resolve(n));if(!anchors(state).equals(anchors(next)))throw new IOException("Anchor positions differ; restore a matching full world backup offline.");backup();write(file,JSON.toJson(next));state=next;dirty=false;}
    static Set<String> anchors(State s){Set<String> out=new HashSet<>();s.claims.values().forEach(m->m.values().forEach(c->out.add(c.dimension+":"+c.physicalX()+":"+c.y+":"+c.physicalZ()+":"+c.radius)));return out;}
}
