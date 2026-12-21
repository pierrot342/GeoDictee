package fr.geodictee.ime;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.SpeechRecognizer;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;

public class SetupActivity extends Activity {
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView scroll=new ScrollView(this);
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(20*getResources().getDisplayMetrics().density);
        l.setPadding(p,p,p,p);
        TextView title=new TextView(this);
        title.setTextSize(27); title.setText("GéoDictée "+BuildConfig.VERSION_NAME);
        l.addView(title);
        TextView intro=new TextView(this);
        intro.setText("Dictée géologique pour les champs texte de QField et des autres applications.\n\n1. Autoriser le microphone.\n2. Activer GéoDictée dans les claviers Android.\n3. Dans un champ texte, sélectionner GéoDictée.\n\nRetour clavier : appui court pour revenir au clavier précédent, appui long pour choisir un autre clavier. Le mode hors ligne dépend du modèle vocal Android.");
        l.addView(intro);
        Button perm=new Button(this); perm.setText("Autoriser le microphone");
        perm.setOnClickListener(v -> {
            if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},101);
            else perm.setText("Microphone autorisé");
        }); l.addView(perm);
        Button enable=new Button(this); enable.setText("Activer GéoDictée dans Android");
        enable.setOnClickListener(v->startActivity(new Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))); l.addView(enable);
        Button select=new Button(this); select.setText("Choisir un clavier");
        select.setOnClickListener(v->getSystemService(InputMethodManager.class).showInputMethodPicker()); l.addView(select);
        TextView support=new TextView(this);
        support.setText("Moteur hors connexion détecté : "+(SpeechRecognizer.isOnDeviceRecognitionAvailable(this)?"oui (modèle de langue à vérifier)":"non"));
        l.addView(support);
        TextView personalTitle=new TextView(this);personalTitle.setTextSize(22);personalTitle.setText("Lexique personnel / Personal vocabulary");l.addView(personalTitle);
        TextView instructions=new TextView(this);instructions.setText("Utilise le clavier Samsung pour saisir les mots. Ajoute un terme seul ou indique ce que le moteur comprend à sa place. Les corrections sont appliquées aux mots entiers, dans la langue choisie.\nUse your regular keyboard to add a term or an observed misrecognition.");l.addView(instructions);
        Spinner languages=new Spinner(this);languages.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,new String[]{"Français","English"}));l.addView(languages);
        EditText correct=new EditText(this);correct.setSingleLine(true);correct.setHint("Terme correct / Correct term");l.addView(correct);
        EditText wrong=new EditText(this);wrong.setSingleLine(true);wrong.setHint("Erreur entendue (facultatif) / Misrecognition (optional)");l.addView(wrong);
        Button save=new Button(this);save.setText("Ajouter / Add");l.addView(save);
        TextView result=new TextView(this);l.addView(result);
        save.setOnClickListener(v->{
            PersonalLexicon lex=new PersonalLexicon(this,languages.getSelectedItemPosition()==0);
            if(lex.add(correct.getText().toString(),wrong.getText().toString())){
                result.setText("Enregistré / Saved ("+lex.words().size()+")");
                correct.setText("");wrong.setText("");
            }else result.setText("Saisis un terme de 1 à 3 mots et, si nécessaire, une erreur différente. / Enter 1–3 words and an optional different misrecognition.");
        });
        scroll.addView(l);setContentView(scroll);
    }
}
