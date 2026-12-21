package fr.geodictee.ime;
import java.util.*;

/** Keep the latest nonempty draft. Only a no-match error permits a draft fallback. */
final class SpeechDraft {
    private List<String> latest=List.of();
    void update(List<String> value){
        List<String> usable=clean(value);
        if(!usable.isEmpty())latest=usable;
    }
    List<String> onFinal(List<String> result){return clean(result);}
    List<String> onError(boolean noMatch){return noMatch?new ArrayList<>(latest):List.of();}
    private static List<String> clean(List<String> value){
        LinkedHashSet<String> out=new LinkedHashSet<>();
        if(value!=null)for(String s:value)if(s!=null&&!s.isBlank())out.add(s.trim());
        return new ArrayList<>(out);
    }
}
