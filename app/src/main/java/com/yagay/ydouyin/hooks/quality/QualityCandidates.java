package com.yagay.ydouyin;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/** Both model and engine use exactly the same complete candidate policy. */
final class QualityCandidates {
    private final Class<?> type;
    private final Method width,height,bitrate;
    QualityCandidates(Class<?> type)throws ReflectiveOperationException{
        this.type=type;width=type.getMethod("getVideoWidth");height=type.getMethod("getVideoHeight");bitrate=type.getMethod("getBitRate");
        if(width.getReturnType()!=int.class||height.getReturnType()!=int.class||bitrate.getReturnType()!=int.class)throw new NoSuchMethodException("bitrate signature changed");
    }
    Object select(Object original,int choice,String layer)throws ReflectiveOperationException{
        if(choice==0||!(original instanceof List<?> list)||list.size()<2||list.size()>128)return original;
        var rates=new ArrayList<QualitySelection.Rate>(list.size());
        for(Object item:list){
            if(!type.isInstance(item)){QualityAudit.kept(layer);return original;}
            rates.add(new QualitySelection.Rate((Integer)width.invoke(item),(Integer)height.invoke(item),(Integer)bitrate.invoke(item)));
        }
        int index=QualitySelection.selectComplete(rates,choice);QualityAudit.record(layer,rates,index,choice);
        return index<0?original:new ArrayList<>(List.of(list.get(index)));
    }
}
