package fr.geodictee.ime;
import android.content.Context;
import java.io.*;
import java.util.*;

final class Lexicon {
    private final Map<String,List<String>> categories = new LinkedHashMap<>();
    private final Set<String> whole = new LinkedHashSet<>();
    private final PersonalLexicon personal;
    private static final String FR_CORE="affleurement|diaclase|diaclases|synclinal|anticlinal|foliation|foliée|schistosité|linéation|pendage|boudinage|boudin|staurotide|disthène|sillimanite|grenat|almandin|muscovite|biotite|feldspath|plagioclase|orthose|quartz|serpentinite|amphibolite|micaschiste|calcschiste|migmatite|nébulite|anatexie|protolithe|métapélite|métabasite|gneiss|gneiss œillé|œil de feldspath|yeux de feldspath|porphyroclaste|porphyroblaste|microplis|plan axial|pli isoclinal|faille inverse|faille normale|zone de cisaillement|linéation d'étirement|périclinal|faciès métamorphique|ophiolite|mylonite|cataclasite|quartzite|filon|aplite|pegmatite|lithologie|paragenèse|granulométrie|oolithe|micrite|sparite|calcaire|grès|marne|conglomérat|stromatolite|foraminifère|nummulite|stratigraphie|turbidite|progradation|diagraphie|géochimie|hydrothermalisme";
    private static final String EN_CORE="outcrop|joint|joints|fracture|syncline|anticline|foliation|foliated|schistosity|lineation|dip|strike|plunge|boudinage|boudin|staurolite|kyanite|sillimanite|garnet|almandine|muscovite|biotite|feldspar|plagioclase|orthoclase|quartz|serpentinite|amphibolite|mica schist|calc-schist|migmatite|nebulite|anatexis|protolith|metapelite|metabasite|gneiss|augen gneiss|feldspar augen|porphyroclast|porphyroblast|axial plane|isoclinal fold|reverse fault|normal fault|shear zone|stretching lineation|periclinal closure|metamorphic facies|ophiolite|mylonite|cataclasite|quartzite|vein|aplite|pegmatite|lithology|paragenesis|grain size|oolite|micrite|sparite|limestone|sandstone|marl|conglomerate|stromatolite|foraminifera|nummulite|stratigraphy|turbidite|progradation|well logging|geochemistry|hydrothermal alteration";
    private final boolean french;
    Lexicon(Context ctx, boolean french) throws IOException {
        this.french=french;
        this.personal=new PersonalLexicon(ctx,french);
        try(BufferedReader br=new BufferedReader(new InputStreamReader(ctx.getAssets().open(french?"fr.tsv":"en.tsv"), java.nio.charset.StandardCharsets.UTF_8))) {
            br.readLine(); String line;
            while((line=br.readLine())!=null) {
                String[] parts=line.split("\t",2);
                if(parts.length!=2||parts[1].isEmpty())continue;
                categories.computeIfAbsent(parts[0], k->new ArrayList<>()).add(parts[1]);
                whole.add(parts[1].toLowerCase(Locale.ROOT));
            }
        }
    }
    String[] topics() {
        ArrayList<String> r=new ArrayList<>();
        r.add(french?"Terrain général":"General fieldwork");
        r.addAll(categories.keySet()); return r.toArray(new String[0]);
    }
    ArrayList<String> bias(String topic) {
        LinkedHashSet<String> selected=new LinkedHashSet<>();
        for(String word:personal.words()){if(selected.size()>=60)break;selected.add(word);}
        selected.addAll(Arrays.asList((french?FR_CORE:EN_CORE).split("\\|")));
        // Limit the hint payload: service-specific handling and limits are unknown.
        List<String> list=categories.get(topic);
        if(list!=null) for(String t:list) { if(selected.size()>=220)break; selected.add(t); }
        else {
            // Give every category some coverage in general mode, not only the first.
            for(int i=0;i<15 && selected.size()<220;i++)
                for(List<String> terms:categories.values()) if(i<terms.size()&&selected.size()<220)selected.add(terms.get(i));
        }
        return new ArrayList<>(selected);
    }
    int size(){return whole.size();}
    Collection<String> allTerms(){
        LinkedHashSet<String> terms=new LinkedHashSet<>(personal.words());
        for(List<String> items:categories.values())terms.addAll(items);
        return terms;
    }
    Collection<String> topicTerms(String topic){return categories.getOrDefault(topic,Collections.emptyList());}
    Map<String,String> personalRules(){return personal.rules();}
    boolean learn(String correct,String wrong){return personal.add(correct,wrong);}
}
