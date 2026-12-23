package dev.foundry;
import dan200.computercraft.api.peripheral.*;
import dan200.computercraft.api.lua.LuaFunction;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import java.util.ArrayList;
import java.util.List;

public final class Peripheral implements IPeripheral {
    final Works works;
    final List<IComputerAccess> computers=new ArrayList<>();
    Peripheral(Works w){works=w;}
    static void register(RegisterCapabilitiesEvent e){
        if(!Integrations.computercraft())return;
        e.registerBlockEntity(PeripheralCapability.get(),Foundry.WORKS.get(),(be,side)->new Peripheral(be));
    }
    public String getType(){return "foundry_gantry";}
    public boolean equals(IPeripheral other){return other instanceof Peripheral p&&p.works==works;}
    public void attach(IComputerAccess computer){computers.add(computer);}
    public void detach(IComputerAccess computer){computers.remove(computer);}
    void signal(String event,Object... args){
        for(var computer:List.copyOf(computers))computer.queueEvent(event,args);
    }
    boolean control(){return works.owner!=null&&works.auto;}
    @LuaFunction(mainThread=true) public final int getRPM(){return (int)works.getSpeed();}
    @LuaFunction(mainThread=true) public final int getProgress(){return works.job<0?0:works.progress*100/Works.FINISH;}
    @LuaFunction(mainThread=true) public final String getDesign(){return Catalog.get(works.selected).id();}
    @LuaFunction(mainThread=true) public final String getFault(){return works.structure(works.job>=0?works.job:works.selected);}
    @LuaFunction(mainThread=true) public final String getOwner(){return works.owner==null?"":works.owner.toString();}
    @LuaFunction(mainThread=true) public final String getJob(){return works.job<0?"":Catalog.get(works.job).id();}
    @LuaFunction(mainThread=true) public final boolean isBusy(){return works.job>=0;}
    @LuaFunction(mainThread=true) public final boolean isExport(){return works.auto;}
    @LuaFunction(mainThread=true) public final int getQueue(){return works.queue.size();}
    @LuaFunction(mainThread=true) public final int getSelected(){return works.selected;}
    @LuaFunction(mainThread=true) public final boolean hasOutput(){return !works.inventory.getStackInSlot(9).isEmpty();}
    @LuaFunction(mainThread=true) public final int getOutputEnergy(){
        var stack=works.inventory.getStackInSlot(9);
        return stack.getItem() instanceof Suit?Suit.read(stack).getInt("energy"):0;
    }
    @LuaFunction(mainThread=true) public final boolean start(){
        if(!control()||works.job>=0)return false;
        works.start();works.setChanged();
        boolean started=works.job>=0;
        if(started)signal("foundry_start",Catalog.get(works.job).id());
        return started;
    }
    @LuaFunction(mainThread=true) public final boolean stop(){
        if(!control()||works.job<0)return false;
        works.job=-1;works.progress=0;works.repeat=false;works.setChanged();works.sendData();
        signal("foundry_stop");
        return true;
    }
    @LuaFunction(mainThread=true) public final boolean select(String design){
        if(!control()||design==null)return false;
        for(var form:Catalog.FORMS)if(form.id().equals(design)){
            if(!works.unlocked(form.index()))return false;
            works.selected=form.index();works.setChanged();works.sendData();
            signal("foundry_select",design);
            return true;
        }
        return false;
    }
    @LuaFunction(mainThread=true) public final boolean setExport(boolean enabled){
        if(works.owner==null)return false;
        works.auto=enabled;works.setChanged();works.sendData();
        signal("foundry_export",enabled);
        return true;
    }
    @LuaFunction(mainThread=true) public final boolean enqueue(){
        if(!control()||works.queue.size()>=Works.LIMIT||!works.unlocked(works.selected))return false;
        works.queue.addLast(works.selected);works.setChanged();
        signal("foundry_queue",works.queue.size());
        return true;
    }
}
