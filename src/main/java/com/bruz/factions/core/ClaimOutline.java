package com.bruz.factions.core;

import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.util.*;

/** Union of unit chunk squares. No Minecraft or client dependencies. */
public final class ClaimOutline {
    private ClaimOutline() {}
    public record Point(int x,int z) {}
    public record Polygon(List<Point> outer,List<List<Point>> holes) {}
    private record Ring(List<Point> points,long area,Path2D.Double path) {}

    public static List<Polygon> merge(Collection<Point> chunks) {
        if(chunks.isEmpty())return List.of();
        // All rectangles have the same winding. One Area construction cancels
        // internal edges, preserves cavities and separates corner-only contacts.
        Path2D.Double input=new Path2D.Double(Path2D.WIND_NON_ZERO);
        chunks.stream().distinct().sorted(Comparator.comparingInt(Point::x).thenComparingInt(Point::z)).forEach(p->{
            input.moveTo(p.x,p.z);
            input.lineTo(p.x+1.0,p.z);
            input.lineTo(p.x+1.0,p.z+1.0);
            input.lineTo(p.x,p.z+1.0);
            input.closePath();
        });
        var it=new Area(input).getPathIterator(null);
        var points=new ArrayList<Point>();
        var outers=new ArrayList<Ring>();
        var holes=new ArrayList<Ring>();
        double[] coords=new double[6];
        while(!it.isDone()){
            switch(it.currentSegment(coords)){
                case PathIterator.SEG_MOVETO,PathIterator.SEG_LINETO ->
                    points.add(new Point((int)Math.round(coords[0]),(int)Math.round(coords[1])));
                case PathIterator.SEG_CLOSE -> {
                    var ring=ring(points);
                    // Java Area canonicalizes exterior contours clockwise and
                    // holes counterclockwise in the mathematical x/z plane.
                    if(ring.area<0)outers.add(ring);else holes.add(ring);
                    points.clear();
                }
                default -> throw new IllegalStateException("Non-linear chunk outline");
            }
            it.next();
        }
        // Each hole belongs to its smallest enclosing exterior (nested islands
        // are separate polygons). Test an interior sample, not a boundary point.
        var assigned=new HashMap<Ring,List<List<Point>>>();
        for(var hole:holes){
            var a=hole.points.get(0);var b=hole.points.get(1);
            double dx=b.x-a.x,dz=b.z-a.z,len=Math.hypot(dx,dz);
            double x=(a.x+b.x)/2.0-dz/len*0.25,z=(a.z+b.z)/2.0+dx/len*0.25;
            Ring owner=outers.stream().filter(o->o.path.contains(x,z))
                .min(Comparator.comparingLong(o->Math.abs(o.area))).orElseThrow();
            assigned.computeIfAbsent(owner,k->new ArrayList<>()).add(oriented(hole.points,false));
        }
        var result=new ArrayList<Polygon>();
        for(var outer:outers)
            result.add(new Polygon(oriented(outer.points,true),List.copyOf(assigned.getOrDefault(outer,List.of()))));
        return List.copyOf(result);
    }

    private static Ring ring(List<Point> raw){
        var p=new ArrayList<Point>();
        for(var point:raw)if(p.isEmpty()||!p.getLast().equals(point))p.add(point);
        if(p.size()>1&&p.getFirst().equals(p.getLast()))p.removeLast();
        // Remove redundant collinear vertices, including at the closing seam.
        var simplified=new ArrayList<Point>();
        for(int i=0;i<p.size();i++){
            Point a=p.get((i+p.size()-1)%p.size()),b=p.get(i),c=p.get((i+1)%p.size());
            if((a.x==b.x&&b.x==c.x)||(a.z==b.z&&b.z==c.z))continue;
            simplified.add(b);
        }
        if(simplified.size()<3)throw new IllegalStateException("Degenerate chunk outline");
        Path2D.Double path=new Path2D.Double();
        Point first=simplified.getFirst();path.moveTo(first.x,first.z);
        for(int i=1;i<simplified.size();i++){var point=simplified.get(i);path.lineTo(point.x,point.z);}
        path.closePath();
        return new Ring(List.copyOf(simplified),signedArea(simplified),path);
    }

    public static long signedArea(List<Point> ring){
        long area=0;
        for(int i=0;i<ring.size();i++){var a=ring.get(i);var b=ring.get((i+1)%ring.size());area+=(long)a.x*b.z-(long)b.x*a.z;}
        return area;
    }
    private static List<Point> oriented(List<Point> ring,boolean positive){
        // JourneyMap expects positive outer winding and negative hole winding.
        return List.copyOf((signedArea(ring)>0)==positive?ring:ring.reversed());
    }
}
