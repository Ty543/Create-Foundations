package dev.foundry;
import dan200.computercraft.api.peripheral.*;
import dan200.computercraft.api.lua.LuaFunction;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
public final class Peripheral implements IPeripheral {
    final Works works;
    Peripheral(Works w){works=w;}
    static void register(RegisterCapabilitiesEvent e){e.registerBlockEntity(PeripheralCapability.get(),Foundry.WORKS.get(),(be,side)->new Peripheral(be));}
    public String getType(){return "foundry_gantry";}
    public boolean equals(IPeripheral other){return other instanceof Peripheral p&&p.works==works;}
    @LuaFunction(mainThread=true) public final int getRPM(){return (int)works.getSpeed();}
    @LuaFunction(mainThread=true) public final int getProgress(){return works.progress*100/Works.FINISH;}
    @LuaFunction(mainThread=true) public final String getDesign(){return Catalog.get(works.selected).id();}
    @LuaFunction(mainThread=true) public final String getFault(){return works.structure(works.selected);}
    @LuaFunction(mainThread=true) public final boolean start(){
        if(!works.auto||works.owner==null||works.job>=0)return false;
        works.start();works.setChanged();return works.job>=0;
    }
}
