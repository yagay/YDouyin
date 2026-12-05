package com.yagay.ydouyin;
import java.net.URI;
final class WebDavTarget {
    static URI directory(String address){
        URI base=URI.create(address);if(!"https".equalsIgnoreCase(base.getScheme())||base.getHost()==null||base.getUserInfo()!=null||base.getRawQuery()!=null||base.getRawFragment()!=null)throw new IllegalArgumentException();
        String path=base.getRawPath();if(path==null||path.isEmpty())path="/";if(!path.endsWith("/"))path+="/";
        return URI.create("https://"+base.getRawAuthority()+path);
    }
    static URI destination(String address,String filename){
        URI base=directory(address);
        if(filename==null||filename.isBlank()||filename.contains("/")||filename.contains("\\")||filename.equals(".")||filename.equals("..")||filename.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException();
        try{String path=base.getRawPath();if(path==null||path.isEmpty())path="/";if(!path.endsWith("/"))path+="/";String segment=new URI(null,null,"/"+filename,null).getRawPath().substring(1);return URI.create("https://"+base.getRawAuthority()+path+segment);}
        catch(java.net.URISyntaxException e){throw new IllegalArgumentException(e);}
    }
}
