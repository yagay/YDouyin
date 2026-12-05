package com.yagay.ydouyin;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.IdentityHashMap;

/** Immutable host-model adapters, shared for the exact loader/settings identity. */
final class HostAdapters {
    private static final IdentityHashMap<ClassLoader,IdentityHashMap<SharedPreferences,MediaSaver>> MEDIA=new IdentityHashMap<>();
    private static final IdentityHashMap<Class<?>,PlaybackTools> TOOLS=new IdentityHashMap<>();
    static synchronized MediaSaver media(Context c,SharedPreferences p,ClassLoader loader)throws ReflectiveOperationException{
        var group=MEDIA.computeIfAbsent(loader,k->new IdentityHashMap<>());var existing=group.get(p);if(existing!=null)return existing;
        var created=new MediaSaver(c.getApplicationContext(),p,loader);group.put(p,created);return created;
    }
    static synchronized PlaybackTools tools(Class<?> type)throws ReflectiveOperationException{var existing=TOOLS.get(type);if(existing!=null)return existing;var created=new PlaybackTools(type);TOOLS.put(type,created);return created;}
    static synchronized void clear(){MEDIA.clear();TOOLS.clear();}
}
