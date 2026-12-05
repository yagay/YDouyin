package com.yagay.ydouyin;
public final class ExtendedRegressionTest {
    private static int checks;
    private static void eq(Object actual,Object expected){if(!java.util.Objects.equals(actual,expected))throw new AssertionError(actual+" != "+expected);checks++;}
    private static void reject(Runnable r){try{r.run();}catch(IllegalArgumentException e){checks++;return;}throw new AssertionError("Accepted invalid input");}
    public static void main(String[] args){
        eq(AspectFit.fit(1080,1920,1920,1080),new AspectFit.Size(1080,608));
        eq(AspectFit.fit(1080,1920,1080,1920),new AspectFit.Size(1080,1920));
        eq(AspectFit.fit(1920,1080,1080,1920),new AspectFit.Size(608,1080));
        eq(AspectFit.fit(200,100,100,100),new AspectFit.Size(100,100));
        eq(AspectFit.fit(101,100,200,100),new AspectFit.Size(101,51));
        reject(()->AspectFit.fit(0,100,100,100));reject(()->AspectFit.fit(100,100,0,100));
        var fuse=new HookFuse(3);eq(fuse.open(),false);eq(fuse.failure(),false);eq(fuse.failure(),false);fuse.success();eq(fuse.failure(),false);eq(fuse.open(),false);eq(fuse.failure(),false);eq(fuse.failure(),true);eq(fuse.open(),true);fuse.success();eq(fuse.open(),true);eq(fuse.failure(),false);
        reject(()->new HookFuse(0));
        eq(WebDavTarget.directory("https://nas.example/dav").toASCIIString(),"https://nas.example/dav/");
        eq(WebDavTarget.directory("https://nas.example/dav%20folder/").toASCIIString(),"https://nas.example/dav%20folder/");
        eq(WebDavTarget.directory("https://nas.example").toASCIIString(),"https://nas.example/");
        reject(()->WebDavTarget.directory("http://nas.example"));reject(()->WebDavTarget.directory("https://user:secret@nas.example"));reject(()->WebDavTarget.directory("https://nas.example/?token=secret"));
        System.out.println(checks+" aspect, fuse and WebDAV directory checks passed");
    }
}
