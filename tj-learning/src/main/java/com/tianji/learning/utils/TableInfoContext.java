package com.tianji.learning.utils;

public class TableInfoContext {
    private static final ThreadLocal<String> TL=new ThreadLocal<>();

    public static void setInfo(String info){
        TL.set(info);
    }

    public static String getInf(){
        return TL.get();
    }

    public static void remove(){
        TL.remove();
    }
}
