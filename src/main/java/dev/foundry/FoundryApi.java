package dev.foundry;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Extension surface for add-ons. Register items with NeoForge as normal. */
public final class FoundryApi {
    private FoundryApi(){}
    @FunctionalInterface public interface Drive { void tick(ServerPlayer pilot,long gameTime); }
    public record Frame(ResourceLocation id,Catalog.Form base,Drive drive){
        public Frame {
            Objects.requireNonNull(id);Objects.requireNonNull(base);Objects.requireNonNull(drive);
            if(base.index()<0||base.index()>=22)throw new IllegalArgumentException("Expected a regular chassis");
        }
    }
    static final Map<ResourceLocation,Frame> FRAMES=new ConcurrentHashMap<>();
    static final Map<Item,Drive> ATTACHMENTS=new ConcurrentHashMap<>();
    /** For use in the add-on item registry supplier. Base mobility remains active. */
    public static Suit create(Frame frame){
        if(FRAMES.putIfAbsent(frame.id(),frame)!=null)throw new IllegalArgumentException("Duplicate frame "+frame.id());
        return new Suit(frame.base(),frame);
    }
    /** Call in common setup. Attachments occupy the offhand. */
    public static void attachment(Item item,Drive callback){
        if(ATTACHMENTS.putIfAbsent(item,callback)!=null)throw new IllegalArgumentException("Duplicate attachment");
    }
    public static Optional<Catalog.Form> active(ServerPlayer p){
        return Suit.worn(p).getItem() instanceof Suit?Optional.of(Suit.active(Suit.worn(p))):Optional.empty();
    }
    public static Optional<UUID> serial(ItemStack stack){
        if(stack==null||stack.isEmpty()||!(stack.getItem() instanceof Suit))return Optional.empty();
        var n=Suit.read(stack);return n.hasUUID("serial")?Optional.of(n.getUUID("serial")):Optional.empty();
    }
    static void run(Suit item,ServerPlayer p,long now){
        if(item.extension!=null)item.extension.drive.tick(p,now);
        var attachment=ATTACHMENTS.get(p.getOffhandItem().getItem());
        if(attachment!=null)attachment.tick(p,now);
    }
}
