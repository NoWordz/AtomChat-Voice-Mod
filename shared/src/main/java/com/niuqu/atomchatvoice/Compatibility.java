package com.niuqu.atomchatvoice;
final class Compatibility {
    static boolean available(){
        try {
            Class.forName("com.atom.chat.api.LiveChannel",false,Compatibility.class.getClassLoader()).getMethod("clientTick");
            return true;
        } catch(ReflectiveOperationException | LinkageError missing){
            System.getLogger("atomchatvoice").log(System.Logger.Level.ERROR,"Voice disabled: install the updated AtomChat 1.2.3 build with LiveChannel",missing);
            return false;
        }
    }
}
