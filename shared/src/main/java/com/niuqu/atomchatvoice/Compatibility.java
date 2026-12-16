package com.niuqu.atomchatvoice;
final class Compatibility {
    static boolean available(){
        try {
            Class.forName("com.atom.chat.api.LiveChannel",false,Compatibility.class.getClassLoader()).getMethod("clientTick");
            return true;
        } catch(ReflectiveOperationException | LinkageError missing){
            System.getLogger("atomchatvoice").log(System.Logger.Level.ERROR,"Voice needs AtomChat LiveChannel",missing);
            return false;
        }
    }
    static boolean clientAvailable(){
        if(!available())return false;
        try {
            Class.forName("com.atom.chat.api.ui.ComposerUi$Button",false,Compatibility.class.getClassLoader())
                .getMethod("besideSend",java.util.function.BooleanSupplier.class);
            return true;
        } catch(ReflectiveOperationException | LinkageError missing){
            System.getLogger("atomchatvoice").log(System.Logger.Level.ERROR,"Voice disabled: install the updated AtomChat 1.2.3 build with besideSend",missing);
            return false;
        }
    }
}
