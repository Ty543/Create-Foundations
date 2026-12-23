package dev.foundry;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

public final class Catalog {
    public record Form(String id,int color,int mass,int armor,String module,String material,String hint) {
        public boolean shell(){return index()>22;}
        public int index(){return FORMS.indexOf(this);}
        public int modules(){return id.equals("arachnid")?4:shell()?6:id.equals("falcon")||id.equals("wraith")?2:1;}
        public int capacity(){return shell()?64000:id.equals("omni")?32000:10000+mass*250;}
        public int cost(){return 2+mass/8;}
    }
    public static final List<Form> FORMS = load();
    private static List<Form> load(){
        try(var in=new BufferedReader(new InputStreamReader(Objects.requireNonNull(Catalog.class.getResourceAsStream("/forms.tsv")),StandardCharsets.UTF_8))){
            return in.lines().map(line->{
                String[] a=line.split("\t");
                return new Form(a[0],Integer.parseInt(a[1],16),Integer.parseInt(a[2]),Integer.parseInt(a[3]),a[4],a[5],a[6]);
            }).toList();
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    public static Form get(int i){return FORMS.get(Math.clamp(i,0,FORMS.size()-1));}
    public static final List<String> PARTS= List.of("helmet","torso","arm_l","arm_r","legs","boots","back","shoulders");
    public static final int ALL=(1<<22)-1;
    public static final String[] COMPONENTS=("plate reinforced_plate joint circuit servo core frame cooling nano_alloy unfinished_servo cell blueprint firmware suitcase portable_foundry flux_core cycle_core").split(" ");
    public static final String[] BLOCKS=("frame_post platform arm component_bin upgrade charging_pad workbench beacon").split(" ");
}
