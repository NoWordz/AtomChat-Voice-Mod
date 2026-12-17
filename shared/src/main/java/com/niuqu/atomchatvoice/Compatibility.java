package com.niuqu.atomchatvoice;
final class Compatibility {
    static boolean available(){
        try {
            Class.forName("com.atom.chat.api.LiveChannel",false,Compatibility.class.getClassLoader()).getMethod("clientTick");
            return true;
        } catch(ReflectiveOperationException | LinkageError missing){
            System.getLogger("atomchatvoice").log(System.Logger.Level.ERROR,"Install matching AtomChat 1.2.3 on both sides: earlier builds lack LiveChannel",missing);
            return false;
        }
    }
    static boolean clientAvailable(){
        if(!available())return false;
        try {
            Class.forName("com.atom.chat.api.ui.ComposerUi$Button",false,Compatibility.class.getClassLoader())
                .getMethod("besideSend",java.util.function.BooleanSupplier.class);
            var loader = Compatibility.class.getClassLoader();
            Class.forName("com.atom.chat.api.ui.LiveBody", false, loader).getMethod("bannerLabel");
            Class.forName("com.atom.chat.api.ui.NavigationUi$Panel", false, loader);
            Class.forName("com.atom.chat.api.ui.NavigationUi", false, loader).getMethod("registerPanel", String.class, int.class, java.util.function.Supplier.class);
            return true;
        } catch(ReflectiveOperationException | LinkageError missing){
            System.getLogger("atomchatvoice").log(System.Logger.Level.ERROR,"Voice disabled: install the updated AtomChat 1.2.3 build with live HUD and standalone panels",missing);
            return false;
        }
    }
}
