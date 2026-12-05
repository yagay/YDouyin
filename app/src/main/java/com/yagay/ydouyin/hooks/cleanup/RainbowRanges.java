package com.yagay.ydouyin;
final class RainbowRanges {
    static int colorIndex(int seed,int index,int colors){return Math.floorMod((long)seed+index,colors);}
}
