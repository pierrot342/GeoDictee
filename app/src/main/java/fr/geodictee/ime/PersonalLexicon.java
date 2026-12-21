package fr.geodictee.ime;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONObject;
import java.util.*;

final class PersonalLexicon {
    private final SharedPreferences prefs;
    private final String language;
    PersonalLexicon(Context c,boolean french){
        prefs=c.getSharedPreferences("geodictee_personal",Context.MODE_PRIVATE);
        language=french?"fr":"en";
    }
    Set<String> words(){return new LinkedHashSet<>(prefs.getStringSet(language+"_words",Collections.emptySet()));}
    Map<String,String> rules(){
        Map<String,String> result=new LinkedHashMap<>();
        try{
            JSONObject j=new JSONObject(prefs.getString(language+"_rules","{}"));Iterator<String> it=j.keys();
            while(it.hasNext()){String k=it.next();result.put(k,j.getString(k));}
        }catch(Exception ignored){}
        return result;
    }
    boolean add(String correct,String wrong){
        correct=correct.trim();wrong=wrong.trim();
        String norm=GeoCorrector.normalize(correct);
        if(norm.isBlank()||norm.length()>60||norm.split(" ").length>3)return false;
        if(!wrong.isBlank()&&!GeoCorrector.learnable(wrong,correct))return false;
        Set<String> w=words();w.add(correct);
        Map<String,String> r=rules();
        if(!wrong.isBlank())r.put(GeoCorrector.normalize(wrong),correct);
        JSONObject json=new JSONObject(r);
        prefs.edit().putStringSet(language+"_words",w).putString(language+"_rules",json.toString()).apply();
        return true;
    }
}
