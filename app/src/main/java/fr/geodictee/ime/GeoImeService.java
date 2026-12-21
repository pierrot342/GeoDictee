package fr.geodictee.ime;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.inputmethodservice.InputMethodService;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GeoImeService extends InputMethodService {
    private SpeechRecognizer recognizer;
    private Lexicon lexicon;
    private boolean french=true, offline=true, listening=false, allowed=false;
    private boolean awaiting=false;
    private Spinner topics, alternatives;
    private TextView status, preview;
    private Button mic, insert, lang, mode, download, learn, switcher;
    private final ExecutorService correctionExecutor=Executors.newSingleThreadExecutor();
    private final Handler main=new Handler(Looper.getMainLooper());
    private String rawTop="";
    private ArrayList<String> candidates=new ArrayList<>();
    private int generation=0;
    private String tr(String fr,String en){return french?fr:en;}
    private int dp(int value){return (int)(getResources().getDisplayMetrics().density*value+0.5f);}
    private Button b(String s){Button b=new Button(this); b.setText(s); b.setAllCaps(false); return b;}
    @Override public boolean onEvaluateFullscreenMode(){return false;}
    @Override public View onCreateInputView(){
        LinearLayout root=new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(6),dp(2),dp(6),dp(4));
        root.setBackgroundColor(0xffe7ecee);
        LinearLayout top=new LinearLayout(this);
        lang=b("FR"); mode=b("Hors ligne"); download=b("Modèle"); switcher=b("Retour clavier");
        top.addView(lang,new LinearLayout.LayoutParams(0,dp(48),1));
        top.addView(mode,new LinearLayout.LayoutParams(0,dp(48),2));
        top.addView(download,new LinearLayout.LayoutParams(0,dp(48),1.2f));
        top.addView(switcher,new LinearLayout.LayoutParams(0,dp(48),2f));root.addView(top);
        topics=new Spinner(this);root.addView(topics,new LinearLayout.LayoutParams(-1,dp(42)));
        status=new TextView(this); status.setTextColor(0xff20363f);status.setPadding(dp(6),dp(3),dp(6),dp(3));root.addView(status);
        preview=new TextView(this); preview.setTextColor(0xff192b30);preview.setTextSize(17);preview.setMinLines(2);preview.setMaxLines(4);preview.setPadding(dp(8),dp(6),dp(8),dp(6));root.addView(preview);
        alternatives=new Spinner(this); alternatives.setVisibility(View.GONE);root.addView(alternatives,new LinearLayout.LayoutParams(-1,dp(42)));
        learn=b("Mémoriser cette correction");learn.setVisibility(View.GONE);root.addView(learn,new LinearLayout.LayoutParams(-1,dp(48)));
        LinearLayout controls=new LinearLayout(this);
        mic=b("🎙 Dicter"); insert=b("Insérer"); Button space=b("Espace");Button erase=b("⌫");
        controls.addView(mic,new LinearLayout.LayoutParams(0,dp(58),2));
        controls.addView(insert,new LinearLayout.LayoutParams(0,dp(58),1.5f));
        controls.addView(space,new LinearLayout.LayoutParams(0,dp(58),1));
        controls.addView(erase,new LinearLayout.LayoutParams(0,dp(58),0.7f));root.addView(controls);
        lang.setOnClickListener(v->{cancelSpeech();french=!french;clearPreview();loadLexicon();space.setText(tr("Espace","Space"));refresh();});
        mode.setOnClickListener(v->{
            cancelSpeech();
            if(offline){
                offline=false;
                status.setText(tr("Mode en ligne : le moteur Android peut transmettre l'audio. Appuie sur Dicter pour commencer.","Online: Android speech provider may transmit audio. Tap Dictate to start."));
            }else{offline=true; status.setText(tr("Mode hors ligne.","Offline mode."));}
            refresh();
        });
        switcher.setOnClickListener(v->{cancelSpeech();refresh();if(!switchToPreviousInputMethod())getSystemService(InputMethodManager.class).showInputMethodPicker();});
        switcher.setOnLongClickListener(v->{cancelSpeech();refresh();getSystemService(InputMethodManager.class).showInputMethodPicker();return true;});
        learn.setOnClickListener(v->learnCandidate());
        download.setOnClickListener(v->downloadModel());
        mic.setOnClickListener(v->{if(listening){listening=false;awaiting=true; if(recognizer!=null)recognizer.stopListening();status.setText(tr("Transcription…","Transcribing…"));refresh();}else if(!awaiting)startSpeech();});
        insert.setOnClickListener(v->insertCandidate());
        space.setOnClickListener(v->{if(allowed&&getCurrentInputConnection()!=null)getCurrentInputConnection().commitText(" ",1);});
        erase.setOnClickListener(v->{if(allowed&&getCurrentInputConnection()!=null)getCurrentInputConnection().deleteSurroundingText(1,0);});
        alternatives.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            @Override public void onItemSelected(AdapterView<?> p,View v,int pos,long id){ if(pos<candidates.size())preview.setText(candidates.get(pos)); refresh(); }
            @Override public void onNothingSelected(AdapterView<?> p){}
        });
        loadLexicon();refresh();
        return root;
    }
    private void loadLexicon(){
        try{
            lexicon=new Lexicon(this,french);
            ArrayAdapter<String> a=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,lexicon.topics());topics.setAdapter(a);
            status.setText(tr("Entrées du lexique : ","Lexicon entries: ")+lexicon.size());
        }catch(IOException e){lexicon=null;status.setText(tr("Lexique indisponible.","Lexicon unavailable."));}
    }
    private void refresh(){
        if(mic==null)return;
        lang.setText(french?"FR":"EN");mode.setText(offline?tr("Hors ligne","Offline"):tr("En ligne","Online"));
        download.setText(tr("Modèle","Model"));download.setEnabled(offline&&!listening&&!awaiting);
        mic.setText(listening?tr("■ Arrêter","■ Stop"):tr("🎙 Dicter","🎙 Dictate"));
        mic.setEnabled(allowed&&!awaiting&&lexicon!=null);insert.setEnabled(allowed&&!listening&&!awaiting&&!candidates.isEmpty());
        topics.setEnabled(!listening&&!awaiting);
        switcher.setText(tr("Retour clavier","Back to keyboard"));
        learn.setText(tr("Mémoriser cette correction","Learn this correction"));
        boolean canLearn=allowed&&!listening&&!awaiting&&lexicon!=null&&GeoCorrector.learnable(rawTop,selectedCandidate());
        learn.setVisibility(canLearn?View.VISIBLE:View.GONE);
    }
    @Override public void onStartInputView(EditorInfo info,boolean restarting){
        super.onStartInputView(info,restarting);cancelSpeech();clearPreview();
        loadLexicon();
        int type=info.inputType, cls=type&InputType.TYPE_MASK_CLASS, var=type&InputType.TYPE_MASK_VARIATION;
        allowed=cls==InputType.TYPE_CLASS_TEXT && var!=InputType.TYPE_TEXT_VARIATION_PASSWORD && var!=InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD && var!=InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD;
        if(!allowed&&status!=null)status.setText(tr("Dictée désactivée pour ce champ.","Dictation disabled for this field."));
        refresh();
    }
    @Override public void onFinishInputView(boolean finishingInput){cancelSpeech();clearPreview();allowed=false;refresh();super.onFinishInputView(finishingInput);}
    @Override public void onDestroy(){cancelSpeech();correctionExecutor.shutdownNow();super.onDestroy();}
    private Intent intent(){
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,french?"fr-FR":"en-GB");
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,5);
        i.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,offline);
        if(lexicon!=null)i.putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS,lexicon.bias(String.valueOf(topics.getSelectedItem())));
        return i;
    }
    private SpeechRecognizer makeRecognizer(){
        if(offline){
            if(!SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){
                status.setText(tr("Moteur hors ligne non disponible. Aucun envoi en ligne.","Offline recognizer unavailable. Nothing sent online."));
                return null;
            }
            return SpeechRecognizer.createOnDeviceSpeechRecognizer(this);
        }
        if(!SpeechRecognizer.isRecognitionAvailable(this)){status.setText(tr("Moteur vocal indisponible.","Speech recognizer unavailable."));return null;}
        return SpeechRecognizer.createSpeechRecognizer(this);
    }
    private void startSpeech(){
        if(!allowed||lexicon==null)return;
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            status.setText(tr("Ouvre GéoDictée et autorise le microphone.","Open GéoDictée and grant microphone access."));return;
        }
        cancelSpeech();clearPreview();
        final int token=++generation;
        try{
            recognizer=makeRecognizer(); if(recognizer==null){refresh();return;}
            recognizer.setRecognitionListener(new RecognitionListener(){
                private boolean valid(){return token==generation;}
                @Override public void onReadyForSpeech(Bundle p){if(valid())status.setText(tr("Écoute… parle naturellement.","Listening… speak naturally."));}
                @Override public void onBeginningOfSpeech(){}
                @Override public void onRmsChanged(float rms){}
                @Override public void onBufferReceived(byte[] buffer){}
                @Override public void onEndOfSpeech(){if(valid()){listening=false;awaiting=true;refresh();status.setText(tr("Transcription…","Transcribing…"));}}
                @Override public void onError(int e){
                    if(!valid())return;listening=false;awaiting=false;
                    status.setText(tr("Dictée interrompue (code ","Dictation interrupted (code ")+e+"). "+tr("Vérifie le modèle de langue ou réessaie.","Check the language model or retry."));
                    refresh();
                }
                @Override public void onResults(Bundle b){
                    if(!valid())return;listening=false;awaiting=true;
                    ArrayList<String> result=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if(result==null||result.isEmpty()){awaiting=false;status.setText(tr("Aucun résultat.","No result."));refresh();return;}
                    final List<String> speech=new ArrayList<>(result);
                    final Lexicon activeLexicon=lexicon;
                    final boolean activeFrench=french;
                    final String topic=String.valueOf(topics.getSelectedItem());
                    status.setText(tr("Recherche dans le lexique géologique…","Checking geological vocabulary…"));refresh();
                    correctionExecutor.execute(()->{
                        ArrayList<String> options;
                        try{
                            options=new GeoCorrector(activeLexicon.allTerms(),activeLexicon.topicTerms(topic),activeFrench,activeLexicon.personalRules()).candidates(speech);
                        }catch(RuntimeException e){
                            options=new ArrayList<>(new LinkedHashSet<>(speech));
                        }
                        final ArrayList<String> ready=options;
                        main.post(()->{if(token==generation&&allowed)displayCandidates(speech.get(0),ready);});
                    });
                }
                @Override public void onPartialResults(Bundle b){
                    if(!valid())return;ArrayList<String> r=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if(r!=null&&!r.isEmpty())preview.setText(r.get(0));
                }
                @Override public void onEvent(int e,Bundle b){}
            });
            listening=true;awaiting=false;refresh();recognizer.startListening(intent());
        }catch(RuntimeException e){cancelSpeech();status.setText(tr("Impossible de démarrer la dictée.","Unable to start dictation."));refresh();}
    }
    private void downloadModel(){
        if(!offline||listening||awaiting||lexicon==null)return;
        cancelSpeech();
        try{
            recognizer=makeRecognizer();if(recognizer==null)return;
            recognizer.triggerModelDownload(intent());
            status.setText(tr("Demande de téléchargement envoyée. Une connexion peut être nécessaire pour installer le modèle.","Model download requested. A connection may be needed to install the model."));
        }catch(RuntimeException e){status.setText(tr("Téléchargement non pris en charge par ce moteur.","Model download not supported by this recognizer."));}
        refresh();
    }
    private String selectedCandidate(){
        if(candidates.isEmpty())return "";
        int pos=Math.max(0,alternatives.getSelectedItemPosition());
        return candidates.get(pos<candidates.size()?pos:0);
    }
    private void displayCandidates(String raw,ArrayList<String> options){
        awaiting=false;
        rawTop=raw==null?"":raw.trim();
        candidates=new ArrayList<>();
        for(String option:options)if(option!=null&&!option.isBlank())candidates.add(option);
        if(candidates.isEmpty()){status.setText(tr("Aucun résultat.","No result."));refresh();return;}
        preview.setText(candidates.get(0));
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,candidates);
        alternatives.setAdapter(adapter);alternatives.setSelection(0);alternatives.setVisibility(candidates.size()>1?View.VISIBLE:View.GONE);
        status.setText(candidates.get(0).equals(rawTop)?tr("Vérifie le texte et les propositions avant insertion.","Review the text and suggestions before inserting."):tr("Correction géologique proposée. Le texte brut reste disponible.","Geological correction suggested. Original text remains available."));
        refresh();
    }
    private void learnCandidate(){
        String chosen=selectedCandidate();
        if(lexicon!=null&&GeoCorrector.learnable(rawTop,chosen)&&lexicon.learn(chosen,rawTop)){
            status.setText(tr("Correction mémorisée dans le lexique personnel.","Correction saved in your personal lexicon."));
        }else status.setText(tr("Mémorisation impossible.","Could not save this correction."));
    }
    private void insertCandidate(){
        if(!allowed||candidates.isEmpty()||awaiting||listening)return;
        int pos=Math.max(0,alternatives.getSelectedItemPosition());
        if(pos>=candidates.size())pos=0;
        InputConnection ic=getCurrentInputConnection();if(ic==null)return;
        String t=candidates.get(pos).trim();
        if(t.isEmpty())return;
        CharSequence prior=ic.getTextBeforeCursor(1,0);
        if(prior!=null&&prior.length()>0&&!Character.isWhitespace(prior.charAt(prior.length()-1))&&Character.isLetterOrDigit(prior.charAt(prior.length()-1))&&Character.isLetterOrDigit(t.charAt(0)))t=" "+t;
        if(ic.commitText(t,1)){clearPreview();status.setText(tr("Texte inséré.","Text inserted."));}else status.setText(tr("Le champ n'a pas accepté le texte.","The field did not accept the text."));
        refresh();
    }
    private void clearPreview(){rawTop="";candidates.clear();if(preview!=null)preview.setText("");if(alternatives!=null)alternatives.setVisibility(View.GONE);}
    private void cancelSpeech(){generation++;listening=false;awaiting=false;if(recognizer!=null){try{recognizer.cancel();recognizer.destroy();}catch(RuntimeException ignored){}recognizer=null;}}
}
