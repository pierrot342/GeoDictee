package fr.geodictee.ime;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/**
 * Pure Java lexical post-processor. Uses a full local lexicon and keeps
 * the speech engine's original transcription as an available candidate.
 * Only explicit known errors and user-approved rules are applied by default.
 */
final class GeoCorrector {
    private static final Pattern WORD=Pattern.compile("[\\p{L}\\p{M}]+(?:['’\\-][\\p{L}\\p{M}]+)*");
    private record Token(int start,int end,String text){}
    private record Term(String text,String key,String phone,int words){}
    private record Match(String term,double score,int distance){}
    private final Map<String,String> rules=new LinkedHashMap<>();
    private final Map<String,Term> exact=new HashMap<>();
    private final Map<Integer,List<Term>> byLength=new HashMap<>();
    private final Set<String> selectedTopic=new HashSet<>();
    private final boolean french;
    GeoCorrector(Collection<String> entries,Collection<String> topic,boolean french,Map<String,String> learned){
        this.french=french;
        for(String t:topic)selectedTopic.add(normalize(t));
        for(String t:entries){
            String key=normalize(t), compact=key.replace(" ","");
            if(key.isEmpty()||compact.length()<3||compact.length()>50||key.split(" ").length>3)continue;
            Term term=new Term(t,key,phonetic(key,french),key.split(" ").length);
            if(exact.putIfAbsent(key,term)==null)
                byLength.computeIfAbsent(compact.length(),n->new ArrayList<>()).add(term);
        }
        // Observed mistakes plus a few orthographic variants. Not blanket homophone replacement.
        if(french){
            rule("diaclage","diaclase");rule("diaclages","diaclases");
            rule("diaclaz","diaclase");rule("diaclaze","diaclase");rule("diaclazes","diaclases");
            rule("dia class","diaclase");rule("dia classe","diaclase");rule("dia clases","diaclases");
            rule("diaklase","diaclase");rule("diaklaz","diaclase");
            rule("storotide","staurotide");rule("storo tide","staurotide");
            rule("archéoptérix","archéoptéryx");rule("archéo ptérix","archéoptéryx");
            rule("archéo pteryx","archéoptéryx");rule("archéoptériks","archéoptéryx");
        }
        for(Map.Entry<String,String> e:learned.entrySet())rule(e.getKey(),e.getValue());
    }
    private void rule(String from,String to){
        String key=normalize(from);if(!key.isEmpty()&&!to.isBlank())rules.put(key,to.trim());
    }
    static String normalize(String s){
        String a=Normalizer.normalize(s.toLowerCase(Locale.ROOT).replace("œ","oe").replace("æ","ae"),Normalizer.Form.NFD);
        return a.replaceAll("\\p{M}+","").replaceAll("[^\\p{L}\\p{N}]+"," ").trim().replaceAll(" +"," ");
    }
    private static String phonetic(String key,boolean french){
        String s=key.replace(" ","");
        if(french){
            s=s.replace("eaux","o").replace("eau","o").replace("aux","o").replace("au","o")
                .replace("ph","f").replace("qu","k").replace("ck","k").replace("gn","ny")
                .replace("ch","sh").replace("ou","u").replace("ai","e").replace("ei","e")
                .replace("y","i").replaceAll("c(?=[eiy])","s").replace("c","k")
                .replaceAll("(?<=[aeiou])s(?=[aeiou])","z").replace("ss","s")
                .replaceAll("([a-z])\\1+","$1");
            // Do not remove arbitrary terminal consonants or collapse all vowels:
            // that would confuse ordinary vocabulary with geological names.
            if(s.length()>5&&s.endsWith("e"))s=s.substring(0,s.length()-1);
        }else s=s.replace("ph","f").replace("ck","k").replace("qu","k").replace("y","i").replaceAll("([a-z])\\1+","$1");
        return s;
    }
    private static List<Token> tokens(String text){
        List<Token> out=new ArrayList<>();Matcher m=WORD.matcher(text);
        while(m.find())out.add(new Token(m.start(),m.end(),m.group()));return out;
    }
    private static boolean adjacent(String text,List<Token> t,int i,int count){
        for(int k=i;k<i+count-1;k++)if(!text.substring(t.get(k).end(),t.get(k+1).start()).isBlank())return false;
        return true;
    }
    private static String adaptCase(String source,String target){
        if(!source.isEmpty()&&!target.isEmpty()&&Character.isUpperCase(source.charAt(0))&&!source.equals(source.toUpperCase(Locale.ROOT)))
            return Character.toUpperCase(target.charAt(0))+target.substring(1);
        return target;
    }
    String applyRules(String raw){
        List<Token> ts=tokens(raw);StringBuilder out=new StringBuilder();int last=0;
        for(int i=0;i<ts.size();){
            Token start=ts.get(i);boolean changed=false;
            for(int n=Math.min(3,ts.size()-i);n>=1;n--){
                if(!adjacent(raw,ts,i,n))continue;
                int end=ts.get(i+n-1).end();String span=raw.substring(start.start(),end);
                String to=rules.get(normalize(span));
                if(to!=null){
                    out.append(raw,last,start.start()).append(adaptCase(span,to));last=end;i+=n;changed=true;break;
                }
            }
            if(!changed)i++;
        }
        return out.append(raw,last,raw.length()).toString();
    }
    // A small bounded Damerau-Levenshtein distance, allowing adjacent transpositions.
    static int distance(String a,String b){
        int n=a.length(),m=b.length();int[] prev2=new int[m+1],prev=new int[m+1],cur=new int[m+1];
        for(int j=0;j<=m;j++)prev[j]=j;
        for(int i=1;i<=n;i++){
            cur[0]=i;
            for(int j=1;j<=m;j++){
                cur[j]=Math.min(Math.min(prev[j]+1,cur[j-1]+1),prev[j-1]+(a.charAt(i-1)==b.charAt(j-1)?0:1));
                if(i>1&&j>1&&a.charAt(i-1)==b.charAt(j-2)&&a.charAt(i-2)==b.charAt(j-1))cur[j]=Math.min(cur[j],prev2[j-2]+1);
            }
            int[] tmp=prev2;prev2=prev;prev=cur;cur=tmp;
        }
        return prev[m];
    }
    private List<Match> matches(String raw,boolean inSentence,int limit){
        String key=normalize(raw), compact=key.replace(" ","");
        if(compact.length()<(inSentence?7:4)||compact.length()>50||exact.containsKey(key))return Collections.emptyList();
        String phone=phonetic(key,french);int words=key.split(" ").length;
        int range=compact.length()>=11?3:2;
        List<Match> found=new ArrayList<>();
        for(int l=Math.max(3,compact.length()-range);l<=compact.length()+range;l++){
            for(Term term:byLength.getOrDefault(l,Collections.emptyList())){
                if(inSentence&&term.words()!=1)continue;
                if(Math.abs(words-term.words())>2)continue;
                String other=term.key().replace(" ","");
                int d=distance(compact,other);
                if(d>3)continue;
                int pd=distance(phone,term.phone());
                double sim=1.0-d/(double)Math.max(compact.length(),other.length());
                double ps=1.0-pd/(double)Math.max(1,Math.max(phone.length(),term.phone().length()));
                int maxD=inSentence?(compact.length()>=12?2:1):(compact.length()>=12?3:compact.length()>=7?2:1);
                boolean admissible=(d<=maxD&&sim>=0.76)||(pd<=1&&d<=3&&ps>=0.83&&sim>=0.65);
                if(!admissible)continue;
                double score=.66*sim+.34*ps+(selectedTopic.contains(term.key())?0.035:0.0);
                if(inSentence&&score<0.82)continue;
                found.add(new Match(term.text(),score,d));
            }
        }
        found.sort(Comparator.comparingDouble(Match::score).reversed().thenComparingInt(Match::distance).thenComparing(Match::term));
        return found.subList(0,Math.min(limit,found.size()));
    }
    /**
     * First candidate is raw, except for explicit rules. A fuzzy result is
     * only an alternative until the user chooses or learns it.
     */
    ArrayList<String> candidates(List<String> speech){
        LinkedHashSet<String> out=new LinkedHashSet<>();
        if(speech==null||speech.isEmpty())return new ArrayList<>();
        String raw=speech.get(0)==null?"":speech.get(0).trim();
        if(raw.isEmpty())return new ArrayList<>();
        String primary=applyRules(raw);
        out.add(primary);out.add(raw);
        List<Token> ts=tokens(primary);
        if(ts.size()<=3){
            for(Match m:matches(primary,false,4))out.add(adaptCase(primary,m.term()));
        }
        // For full sentences, only propose one altered token per alternative.
        // Never reconstruct a whole observation by guessing many terms.
        int proposals=0;
        for(int i=0;i<Math.min(ts.size(),24)&&proposals<5;i++){
            Token t=ts.get(i);
            List<Match> near=matches(t.text(),true,1);
            if(!near.isEmpty()){
                String option=primary.substring(0,t.start())+adaptCase(t.text(),near.get(0).term())+primary.substring(t.end());
                if(out.add(option))proposals++;
            }
        }
        for(int j=1;j<Math.min(speech.size(),5);j++){
            String a=speech.get(j);
            if(a==null||a.isBlank())continue;
            out.add(applyRules(a));out.add(a);
        }
        return new ArrayList<>(out);
    }
    static boolean learnable(String wrong,String right){
        String a=normalize(wrong),b=normalize(right);
        return !a.isBlank()&&!b.isBlank()&&!a.equals(b)&&a.length()<=60&&b.length()<=60&&a.split(" ").length<=3&&b.split(" ").length<=3;
    }
}
