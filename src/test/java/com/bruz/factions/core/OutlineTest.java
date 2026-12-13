package com.bruz.factions.core;
import java.util.*;
import java.awt.geom.Path2D;
import static com.bruz.factions.core.ClaimOutline.*;
public class OutlineTest {
  static Point p(int x,int z){return new Point(x,z);}
  static void check(boolean b){if(!b)throw new AssertionError();}
  static boolean contains(List<Point> ring,double x,double z){var path=new Path2D.Double();path.moveTo(ring.getFirst().x(),ring.getFirst().z());for(var p:ring.subList(1,ring.size()))path.lineTo(p.x(),p.z());path.closePath();return path.contains(x,z);}
  static void verify(Set<Point> chunks){var polygons=merge(chunks);long area=0;for(var poly:polygons){check(signedArea(poly.outer())>0);area+=signedArea(poly.outer());for(var h:poly.holes()){check(signedArea(h)<0);area+=signedArea(h);}}check(area==chunks.size()*2L);for(int x=-6;x<=6;x++)for(int z=-6;z<=6;z++){boolean actual=false;for(var poly:polygons){if(contains(poly.outer(),x+.5,z+.5)&&!holeContains(poly,x+.5,z+.5))actual=true;}check(actual==chunks.contains(p(x,z)));}}
  static boolean holeContains(Polygon poly,double x,double z){return poly.holes().stream().anyMatch(h->contains(h,x,z));}
  public static void main(String[] args){check(merge(List.of()).isEmpty());var adjacent=merge(List.of(p(0,0),p(1,0)));check(adjacent.size()==1&&adjacent.getFirst().outer().size()==4);check(merge(List.of(p(0,0),p(1,1))).size()==2);var ring=new HashSet<Point>();for(int x=-2;x<=2;x++)for(int z=-2;z<=2;z++)if(Math.abs(x)==2||Math.abs(z)==2)ring.add(p(x,z));check(merge(ring).getFirst().holes().size()==1);ring.add(p(0,0));verify(ring);check(merge(ring).size()==2);Random rand=new Random(23);for(int n=0;n<2000;n++){var cells=new HashSet<Point>();for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++)if(rand.nextBoolean())cells.add(p(x,z));verify(cells);}System.out.println("PASS: explicit cases and 2,000 randomized coverage/area checks");}
}
