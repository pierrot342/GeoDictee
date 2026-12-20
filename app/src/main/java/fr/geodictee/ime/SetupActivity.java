package fr.geodictee.ime;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.SpeechRecognizer;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class SetupActivity extends Activity {
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(20*getResources().getDisplayMetrics().density);
        l.setPadding(p,p,p,p);
        TextView title=new TextView(this);
        title.setTextSize(27); title.setText("GéoDictée");
        l.addView(title);
        TextView intro=new TextView(this);
        intro.setText("Un microphone géologique pour les champs de texte de QField et des autres applications. La dictée reste libre. Le lexique spécialisé aide le moteur lorsqu'il prend en charge les mots prioritaires.\n\n1. Autoriser le microphone.\n2. Activer GéoDictée dans les claviers Android.\n3. Dans QField, sélectionner GéoDictée via le sélecteur de clavier.\n\nLa dictée hors connexion dépend de la présence du moteur et du modèle de langue Android. Le mode en ligne est facultatif.");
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
        setContentView(l);
    }
}
