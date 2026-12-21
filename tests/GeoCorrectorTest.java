package fr.geodictee.ime;

import java.nio.file.*;
import java.util.*;

public class GeoCorrectorTest {
    private static int checks=0;
    private static void equal(Object expected,Object actual){
        if(!Objects.equals(expected,actual))throw new AssertionError("Expected "+expected+"; got "+actual);
        checks++;
    }
    private static void check(boolean valid,String message){
        if(!valid)throw new AssertionError(message);
        checks++;
    }
    private static List<String> lexicon(String lang)throws Exception{
        List<String> words=new ArrayList<>();
        for(String row:Files.readAllLines(Path.of("app/src/main/assets/"+lang+".tsv")).subList(1,Files.readAllLines(Path.of("app/src/main/assets/"+lang+".tsv")).size())){
            String[] parts=row.split("\t",2);
            if(parts.length==2)words.add(parts[1]);
        }
        return words;
    }
    public static void main(String[] args)throws Exception{
        List<String> fr=lexicon("fr"),en=lexicon("en");
        check(fr.contains("diaclase"),"Missing diaclase");
        check(fr.contains("archéoptéryx"),"Missing archéoptéryx");
        GeoCorrector f=new GeoCorrector(fr,List.of("diaclase","foliation"),true,Map.of());
        for(String raw:List.of("diaclage","diaclaz","DIA CLASS")){
            ArrayList<String> options=f.candidates(List.of(raw));
            equal("diaclase",options.get(0));
            check(options.contains(raw),"Original is missing: "+raw);
        }
        equal("Une diaclase recoupe la foliation.",f.applyRules("Une DIA CLASS recoupe la foliation."));
        equal("Diaclase",f.applyRules("Diaclaz"));
        equal("diaclase",f.candidates(List.of("diaclase")).get(0));
        equal("diaclases",f.applyRules("diaclageS"));
        equal("Une roche dont la foliation est légèrement effacée.",f.candidates(List.of("Une roche dont la foliation est légèrement effacée.")).get(0));
        equal("archéoptéryx",f.applyRules("archéoptérix"));
        ArrayList<String> fuzzy=f.candidates(List.of("archéoptéryk"));
        equal("archéoptéryk",fuzzy.get(0));
        check(fuzzy.contains("archéoptéryx"),"No fossil suggestion: "+fuzzy);
        GeoCorrector learned=new GeoCorrector(fr,List.of(),true,Map.of("stauro tide","staurotide"));
        equal("Le staurotide est présent.",learned.applyRules("Le stauro tide est présent."));
        equal("DIA CLASS",new GeoCorrector(en,List.of(),false,Map.of()).candidates(List.of("DIA CLASS")).get(0));
        equal("A joint cuts the foliation.",new GeoCorrector(en,List.of(),false,Map.of()).candidates(List.of("A joint cuts the foliation.")).get(0));
        check(GeoCorrector.learnable("stauro tide","staurotide"),"Learning rejected");
        check(!GeoCorrector.learnable("same","same"),"Self-rule accepted");
        check(!GeoCorrector.learnable("this is a whole sentence","other"),"Overlong learning accepted");
        equal(1,GeoCorrector.distance("diaclaz","diaclas"));
        equal(1,GeoCorrector.distance("grante","granet"));
        SpeechDraft draft=new SpeechDraft();
        check(draft.onError(true).isEmpty(),"No partial should yield no result");
        draft.update(List.of("diaclaz"));
        draft.update(List.of("diaclaz storotide"));
        draft.update(List.of(""));
        equal(List.of("diaclaz storotide"),draft.onError(true));
        equal("diaclase staurotide",f.candidates(draft.onError(true)).get(0));
        check(f.candidates(draft.onError(true)).contains("diaclaz storotide"),"Raw partial lost");
        check(draft.onError(false).isEmpty(),"Non-no-match error must not offer draft");
        equal(List.of("diaclase"),draft.onFinal(List.of("diaclase")));
        equal("diaclase story",f.candidates(List.of("diaclaz story")).get(0));
        System.out.println("PASS: "+checks+" checks; FR="+fr.size()+", EN="+en.size());
    }
}
