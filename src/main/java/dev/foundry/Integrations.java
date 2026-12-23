package dev.foundry;
import net.neoforged.fml.ModList;

/** Optional-mod probes that never load JEI, Jade, CC or Sable classes. */
final class Integrations {
    static boolean jei(){return loaded("jei");}
    static boolean jade(){return loaded("jade");}
    static boolean computercraft(){return loaded("computercraft");}
    static boolean sable(){return loaded("sable");}
    static boolean wthit(){return loaded("wthit")||loaded("waila");}
    static boolean loaded(String id){
        try{return ModList.get().isLoaded(id);}
        catch(Throwable ignored){return false;}
    }
}
