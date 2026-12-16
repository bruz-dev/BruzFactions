package com.bruz.factions.client.gui;

import net.minecraft.client.gui.GuiGraphics;

/** Nine-pixel motifs drawn at native GUI scale, independent of font and resource packs. */
enum JournalArt {
    BANNER("#########",
           "#.......#",
           "#...#...#",
           "#..###..#",
           "#...#...#",
           "#.......#",
           ".#.....#.",
           "..##.##..",
           "....#...."),
    MAP("..##....#",
        "##..#####",
        "#..#..#.#",
        "#..#..#.#",
        "#..#..#.#",
        "#..#..#.#",
        "#..#..#.#",
        "####..###",
        "#...##..."),
    PEOPLE("..##.....",
           ".####.##.",
           ".####.##.",
           "..##.....",
           "......##.",
           ".####..##",
           "######.##",
           "######.##",
           "........."),
    CROWN("....#....",
          "#..###..#",
          "##..#..##",
          "###.#.###",
          ".#######.",
          ".#######.",
          ".........",
          ".#######.",
          "........."),
    SLIDERS("..##.....",
            "#########",
            "..##.....",
            "......##.",
            "#########",
            "......##.",
            ".##......",
            "#########",
            ".##......"),
    REFRESH("..####..#",
            ".#....#.#",
            "#......##",
            "#....####",
            ".........",
            "####....#",
            "##......#",
            "#.#....#.",
            "#..####.."),
    SEARCH(".####....",
           "#....#...",
           "#....#...",
           "#....#...",
           "#....#...",
           ".#####...",
           "......#..",
           ".......#.",
           "........#");

    private final String[] rows;
    JournalArt(String... rows){this.rows=rows;}

    static JournalArt tab(String label){
        return switch(label){
            case "Territory" -> MAP;
            case "Members" -> PEOPLE;
            case "Roles" -> CROWN;
            case "Settings" -> SLIDERS;
            case "Refresh" -> REFRESH;
            case "Directory" -> SEARCH;
            default -> BANNER;
        };
    }

    /** A low-contrast skyline, anchored to the bottom of an unused page margin. */
    static void fortress(GuiGraphics g,int x,int base,int width,int flag){
        int mid=x+width/2;
        int stone=0xFF593125,shade=0xFF40241F,light=0xFF9B5B34;
        for(int side:new int[]{-1,1}){
            for(int i=0;i<4;i++){
                int dx=(width/2-4)*i/4;
                int end=(width/2-4)*(i+1)/4;
                int left=mid+(side<0?-end:dx);
                g.fill(left,base-14+i*3,left+end-dx,base,shade);
            }
            int tower=mid+side*25;
            g.fill(tower-5,base-19,tower+5,base,stone);
            g.fill(tower-6,base-20,tower+6,base-18,light);
            for(int i=-1;i<=1;i++)g.fill(tower+5*i-1,base-23,tower+5*i+1,base-20,stone);
            g.fill(tower-1,base-15,tower+1,base-10,light);
        }
        g.fill(mid-21,base-12,mid+21,base,stone);
        g.fill(mid,base-43,mid+1,base-26,light);
        g.fill(mid+1,base-43,mid+13,base-37,flag);
        g.fill(mid+13,base-42,mid+16,base-38,flag);
        g.fill(mid-10,base-27,mid+10,base,stone);
        g.fill(mid-11,base-28,mid+11,base-26,light);
        for(int i=-1;i<=1;i++)g.fill(mid+i*9-2,base-31,mid+i*9+2,base-28,stone);
        g.fill(mid-5,base-10,mid+5,base,shade);
        g.fill(mid-3,base-12,mid+3,base-10,shade);
        for(int i=-1;i<=1;i++)g.fill(mid+i*6-1,base-22,mid+i*6+1,base-18,light);
        g.fill(x,base-1,x+width,base,stone);
    }

    void draw(GuiGraphics g,int x,int y,int color){
        for(int i=0;i<rows.length;i++){
            String row=rows[i];
            for(int start=row.indexOf('#');start>=0;){
                int end=row.indexOf('.',start);
                if(end<0)end=row.length();
                g.fill(x+start,y+i,x+end,y+i+1,color);
                start=row.indexOf('#',end);
            }
        }
    }
}
