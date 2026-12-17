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
            var loader = Compatibility.class.getClassLoader();
            var shortcut = Class.forName("com.atom.chat.api.ui.NavigationUi$Shortcut", false, loader);
            Class.forName("com.atom.chat.api.ui.NavigationUi", false, loader).getMethod("registerShortcut", shortcut);
            return true;
        } catch(ReflectiveOperationException | LinkageError missing){
            System.getLogger("atomchatvoice").log(System.Logger.Level.ERROR,"Voice disabled: install the updated AtomChat 1.2.3 build with besideSend and settings shortcuts",missing);
            return false;
        }
    }
}
