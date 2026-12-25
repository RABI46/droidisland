package com.droidisland.app.assistant;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.*;
import android.provider.CalendarContract;
import android.provider.Settings;
import android.speech.*;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** User-visible, turn-based assistant. All privileged or external actions are explicit. */
public final class AssistantActivity extends Activity {
    private static final int CAPTURE=6401, FILE=6402, IMAGE=6403, SPEECH=6404, MIC=6405, NOTIFY=6406;
    private static final int BG=0xff111217, CARD=0xff282b35, TEXT=0xfff8f6f4, MUTED=0xffc7c9d1, ACCENT=0xff7de3d3;
    private static final String DEFAULT_MODEL="gemini-2.5-flash";
    private LinearLayout panel;
    private EditText input;
    private TextView result, mode;
    private ImageView preview;
    private Button suggestionButton;
    private byte[] image;
    private String suggestion="", response="";
    private AssistantKeyStore keys;
    private android.content.SharedPreferences prefs;
    private ExecutorService executor;
    private Future<?> job;
    private AssistantGeminiClient client;
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean ttsReady=false, listening=false, closed=false, capturePending=false;
    private int generation=0;

    public static boolean open(Context context) {
        try {
            context.startActivity(new Intent(context,AssistantActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP));
            return true;
        }catch(Exception e){return false;}
    }
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        keys=new AssistantKeyStore(this);
        prefs=getSharedPreferences("assistant_settings_local",MODE_PRIVATE);
        executor=Executors.newSingleThreadExecutor();
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        createUi();
        tts=new TextToSpeech(this,status->{
            if(status==TextToSpeech.SUCCESS && tts!=null && !closed) {
                try{
                    Set<Voice> voices=tts.getVoices();
                    if(voices!=null)for(Voice v:voices)if(v.getLocale().getLanguage().equals("fr")&&!v.isNetworkConnectionRequired()){
                        ttsReady=tts.setVoice(v)==TextToSpeech.SUCCESS;break;
                    }
                }catch(Exception ignored){}
            }
        });
    }
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private GradientDrawable rounded(int c,float r){GradientDrawable b=new GradientDrawable();b.setColor(c);b.setCornerRadius(dp(r));return b;}
    private TextView text(String s,int size,int color){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;
    }
    private Button button(String text,Runnable action,boolean primary){
        Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextSize(15);
        b.setTextColor(primary?BG:TEXT);b.setBackground(rounded(primary?ACCENT:CARD,14));
        b.setMinHeight(dp(48));b.setPadding(dp(8),0,dp(8),0);b.setOnClickListener(v->action.run());return b;
    }
    private void add(View v){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(8);panel.addView(v,lp);
    }
    private void row(Button...buttons){
        LinearLayout r=new LinearLayout(this);r.setOrientation(LinearLayout.HORIZONTAL);
        for(Button b:buttons){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.setMargins(dp(3),0,dp(3),0);r.addView(b,lp);}add(r);
    }
    private void createUi() {
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(0x72000000);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(false);
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(18),dp(15),dp(18),dp(16));panel.setBackground(rounded(BG,26));
        scroll.addView(panel,new ScrollView.LayoutParams(-1,-2));
        FrameLayout.LayoutParams sheet=new FrameLayout.LayoutParams(-1,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        sheet.setMargins(dp(12),dp(48),dp(12),dp(14));root.addView(scroll,sheet);
        TextView headline=text("DroidIsland · Assistant",23,TEXT);headline.setTypeface(null,Typeface.BOLD);add(headline);
        mode=text("",14,ACCENT);add(mode);updateMode();
        TextView help=text("Appuie pour parler, ou écris une commande. Aucun micro en veille.",15,MUTED);add(help);
        input=new EditText(this);input.setHint("Ex. Lance un minuteur de 5 minutes");
        input.setTextColor(TEXT);input.setHintTextColor(MUTED);input.setTextSize(16);input.setMinLines(2);input.setMaxLines(5);
        input.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(AssistantPolicy.MAX_PROMPT_CHARS)});
        input.setPadding(dp(12),dp(10),dp(12),dp(10));input.setBackground(rounded(CARD,14));add(input);
        row(button("Commande locale",()->submitLocal(input.getText().toString()),true),button("Micro",this::startVoice,false));
        row(button("Interroger Gemini",this::prepareAi,false),button("Réglages IA",this::settings,false));
        add(button("Dictée Android (en ligne possible)",this::askSystemDictation,false));
        result=text("Exemples : chrono, pomodoro, luminosité 40 %, ouvre Chrome, note : idée.",16,TEXT);
        result.setTextIsSelectable(true);result.setPadding(dp(12),dp(10),dp(12),dp(10));result.setBackground(rounded(CARD,15));add(result);
        suggestionButton=button("Appliquer la suggestion",this::confirmSuggestion,false);suggestionButton.setVisibility(View.GONE);add(suggestionButton);
        row(button("Notes",this::showNotes,false),button("Fichiers",()->pickDocument(false),false),button("Agenda",this::openAgenda,false));
        row(button("Partager écran",this::askCapture,false),button("Image choisie",()->pickDocument(true),false));
        preview=new ImageView(this);preview.setAdjustViewBounds(true);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setMaxHeight(dp(260));preview.setVisibility(View.GONE);add(preview);
        row(button("Effacer image",this::clearImage,false),button("Lire la réponse",this::speak,false));
        row(button("Arrêter",this::cancelCurrent,false),button("Fermer",this::finish,false));
        setContentView(root);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            int top=insets.getSystemWindowInsetTop();sheet.topMargin=Math.max(dp(48),top+dp(12));scroll.setLayoutParams(sheet);return insets;
        });
    }
    private String model(){return prefs.getString("model",DEFAULT_MODEL);}
    private boolean aiEnabled(){return prefs.getBoolean("enabled",false);}
    private void updateMode(){if(mode!=null)mode.setText(aiEnabled()?"Local · Gemini activé sur demande":"Local · IA désactivée");}
    private void show(String r){response=r;result.setText(r);suggestion="";suggestionButton.setVisibility(View.GONE);}
    private void submitLocal(String raw){
        AssistantCommand c=AssistantCommand.parse(raw);
        if(c.kind==AssistantCommand.Kind.UNKNOWN){show("Commande locale non reconnue. Tape « aide » pour les exemples, ou interroge Gemini manuellement.");return;}
        if(c.requiresConfirmation())new AlertDialog.Builder(this).setTitle("Confirmer cette action")
            .setMessage(switch(c.kind){case NOTE->"Enregistrer localement : "+c.text;case BRIGHTNESS->"Régler la luminosité à "+c.number+" % ?";case CALENDAR_ADD->"Préparer cet événement : "+c.text;case DRAFT->"Préparer le texte sans l’envoyer : "+c.text;default->c.text;})
            .setNegativeButton("Annuler",null).setPositiveButton("Confirmer",(d,w)->execute(c)).show();
        else execute(c);
    }
    private void execute(AssistantCommand c){
        try {
            switch(c.kind){
                case HELP -> show("Minuteur 5 minutes · stop minuteur · démarre le chrono · pause chrono · pomodoro · pause musique · morceau suivant · luminosité 40 % · ouvre Chrome · note : texte · notes · fichiers · agenda · événement : titre · message : texte.");
                case BRIGHTNESS -> {
                    if(!Settings.System.canWrite(this)){show("Autorisation de luminosité manquante. Ouvre les paramètres système de DroidIsland.");return;}
                    int value=(int)Math.round(c.number*255/100d);
                    // Do not invoke Shizuku/root; only the official permission.
                    if(!Settings.System.putInt(getContentResolver(),Settings.System.SCREEN_BRIGHTNESS_MODE,Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                        ||!Settings.System.putInt(getContentResolver(),Settings.System.SCREEN_BRIGHTNESS,value)){
                        show("Android a refusé la modification.");return;}
                    int observed=Settings.System.getInt(getContentResolver(),Settings.System.SCREEN_BRIGHTNESS,-1);
                    show(observed==value?"Luminosité réglée à "+c.number+" %.":"Modification demandée, valeur non confirmée.");
                }
                case OPEN_APP -> openApp(c.text);
                case NOTES -> showNotes();
                case NOTE -> saveNote(c.text);
                case FILES -> pickDocument(false);
                case AGENDA -> openAgenda();
                case CALENDAR_ADD -> {
                    Intent i=new Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE,c.text);
                    startActivity(i);show("Événement préparé. Choisis la date et enregistre dans l’agenda.");
                }
                case DRAFT -> {
                    Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,c.text);
                    startActivity(Intent.createChooser(i,"Choisir une application et vérifier le destinataire"));
                    show("Brouillon préparé. Aucun message envoyé.");
                }
                default -> show(AssistantBridge.run(c));
            }
        } catch(Exception e){show("Action indisponible sur cet appareil.");}
    }
    private void openApp(String label) {
        Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> matches=new ArrayList<>();
        String expected=AssistantCommand.normalize(label);
        for(ResolveInfo info:getPackageManager().queryIntentActivities(query,0)){
            String name=AssistantCommand.normalize(info.loadLabel(getPackageManager()).toString());
            if(name.equals(expected))matches.add(info);
        }
        if(matches.size()!=1){show(matches.isEmpty()?"Application introuvable. Utilise son nom exact.":"Plusieurs applications portent ce nom. Précise le nom.");return;}
        ResolveInfo info=matches.get(0);
        Intent i=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setClassName(info.activityInfo.packageName,info.activityInfo.name);
        startActivity(i);show("Ouverture demandée : "+info.loadLabel(getPackageManager()));
    }
    private File notesFile(){return new File(getNoBackupFilesDir(),"assistant-notes.txt");}
    private void saveNote(String note)throws IOException {
        File file=notesFile();byte[] b=(note+"\n").getBytes(StandardCharsets.UTF_8);
        if(file.length()+b.length>64_000){show("Carnet plein. Copie tes notes avant de le vider.");return;}
        try(FileOutputStream out=new FileOutputStream(file,true)){out.write(b);}
        show("Note enregistrée localement.");
    }
    private void showNotes(){
        try{
            File f=notesFile();
            if(!f.isFile()){show("Pas encore de note. Écris : note : ton texte");return;}
            if(f.length()>64_000){show("Carnet trop volumineux.");return;}
            try(FileInputStream in=new FileInputStream(f);ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>64_000)throw new IOException("Note trop longue");out.write(b,0,n);}show(out.toString("UTF-8"));}
        }catch(Exception e){show("Lecture des notes impossible.");}
    }
    private void openAgenda(){
        try {startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("content://com.android.calendar/time/"+System.currentTimeMillis())));show("Agenda ouvert. Aucune donnée lue.");}
        catch(Exception e){show("Aucun agenda disponible.");}
    }
    private void pickDocument(boolean asImage){
        try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(asImage?"image/*":"*/*"),asImage?IMAGE:FILE);}
        catch(Exception e){show("Sélecteur de fichiers indisponible.");}
    }
    private void startVoice(){
        if(listening){stopVoice();show("Écoute arrêtée.");return;}
        if(Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(this)){
            if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
                requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC);return;
            }
            startOnDevice();return;
        }
        askSystemDictation();
    }
    private void askSystemDictation() {
        new AlertDialog.Builder(this).setTitle("Dictée Android")
            .setMessage("La dictée Android peut utiliser Internet. Tu peux aussi saisir du texte.")
            .setNegativeButton("Annuler",null).setPositiveButton("Utiliser la dictée",(d,w)->{
                try {startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE,"fr-FR"),SPEECH);}catch(Exception e){show("Reconnaissance vocale indisponible.");}
            }).show();
    }
    private void startOnDevice(){
        try{
            stopVoice();recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(this);listening=true;
            recognizer.setRecognitionListener(new RecognitionListener(){
                public void onReadyForSpeech(Bundle p){show("J’écoute…");}
                public void onBeginningOfSpeech(){} public void onRmsChanged(float v){} public void onBufferReceived(byte[] b){}
                public void onEndOfSpeech(){} public void onPartialResults(Bundle b){} public void onEvent(int a,Bundle b){}
                public void onError(int error){stopVoice();if(!closed)show("Dictée locale indisponible ou interrompue. Réessaie ou écris la commande.");}
                public void onResults(Bundle b){
                    ArrayList<String> values=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);stopVoice();
                    if(!closed&&values!=null&&!values.isEmpty()){input.setText(values.get(0));show("Dictée prête. Vérifie le texte puis lance la commande.");}
                }
            });
            recognizer.startListening(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE,"fr-FR"));
            show("Écoute locale lancée.");
        }catch(Exception e){stopVoice();show("Reconnaissance locale indisponible.");}
    }
    private void stopVoice(){listening=false;if(recognizer!=null){SpeechRecognizer old=recognizer;recognizer=null;try{old.cancel();old.destroy();}catch(Exception ignored){}}}
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] results){
        super.onRequestPermissionsResult(code,p,results);
        if(code==MIC&&results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED&&Build.VERSION.SDK_INT>=31)startOnDevice();
        if(code==NOTIFY)show(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED?"Autorisation accordée. Appuie à nouveau sur Partager écran.":"Autorise les notifications pour une capture visible.");
    }
    private void settings(){
        LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(18),dp(12),dp(18),dp(12));
        EditText key=new EditText(this);key.setHint("Clé API personnelle (jamais dans le code)");
        key.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText model=new EditText(this);model.setSingleLine();model.setText(model());model.setHint("Modèle Gemini");
        Switch enabled=new Switch(this);enabled.setText("Activer Gemini sur demande");enabled.setChecked(aiEnabled());
        TextView hint=new TextView(this);hint.setText("Une clé est "+(keys.read().isEmpty()?"absente.":"enregistrée.")+" Utilise une clé associée à un projet gratuit. Les requêtes utilisent ton compte et ses quotas ; des frais sont possibles si la facturation est déjà activée sur ton compte Google. L’assistant n’active ni la facturation ni un abonnement.");
        box.addView(hint);box.addView(key);box.addView(model);box.addView(enabled);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("IA facultative").setView(box).setNegativeButton("Annuler",null)
            .setNeutralButton("Effacer la clé",(d,w)->{cancelCurrent();keys.clear();prefs.edit().putBoolean("enabled",false).apply();updateMode();show("Clé effacée. Mode local.");})
            .setPositiveButton("Enregistrer",null).create();
        dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try {
                String m=model.getText().toString().trim(),value=key.getText().toString().trim();
                if(!AssistantPolicy.validModel(m)){model.setError("Identifiant de modèle Gemini attendu.");return;}
                if(enabled.isChecked()&&value.isEmpty()&&keys.read().isEmpty()){key.setError("Une clé personnelle est requise.");return;}
                if(!value.isEmpty())keys.save(value);
                if(!enabled.isChecked())cancelCurrent();
                prefs.edit().putString("model",m).putBoolean("enabled",enabled.isChecked()).apply();updateMode();dialog.dismiss();
                show(enabled.isChecked()?"Gemini configuré. La connexion sera testée lors de la première demande confirmée.":"Mode local.");
            }catch(Exception e){key.setError("Enregistrement sécurisé impossible.");}
        });
    }
    private void prepareAi(){
        if(!aiEnabled()){show("Gemini est désactivé. Configure une clé personnelle si tu souhaites l’utiliser.");return;}
        String prompt=input.getText().toString().trim();
        if(prompt.isEmpty()){show("Écris ta question ou ta demande.");return;}
        byte[] selected=image==null?null:image.clone();
        int bytes=selected==null?0:selected.length;
        if(!AssistantPolicy.canSend(prompt,bytes,true,bytes>0)){show("Texte ou image trop volumineux.");return;}
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);content.setPadding(dp(16),dp(10),dp(16),dp(10));
        TextView label=new TextView(this);label.setText("Le texte suivant sera envoyé à Google Gemini ("+model()+") :\n\n"+prompt+"\n\n"+(bytes>0?"L’image affichée sera également transmise.":"Aucune image.")+"\nNe transmets pas de données confidentielles.");
        content.addView(label);
        if(bytes>0){
            ImageView p=new ImageView(this);p.setAdjustViewBounds(true);p.setMaxHeight(dp(180));p.setImageBitmap(BitmapFactory.decodeByteArray(selected,0,bytes));content.addView(p);
        }
        ScrollView sc=new ScrollView(this);sc.addView(content);
        new AlertDialog.Builder(this).setTitle("Autoriser cette transmission ?").setView(sc).setNegativeButton("Annuler",null)
            .setPositiveButton("Envoyer",(d,w)->requestAi(prompt,selected)).show();
    }
    private void requestAi(String prompt,byte[] selected) {
        // The confirmation dialog above is the only caller.
        String key=keys.read();if(key.isEmpty()){show("Clé indisponible. Reconfigure Gemini.");return;}
        cancelNetwork();int id=++generation;String currentModel=model();
        AssistantGeminiClient next=new AssistantGeminiClient();client=next;AssistantBridge.setAiBusy(true);show("Gemini : demande en cours…");
        job=executor.submit(()->{
            try{
                AssistantGeminiClient.Result r=next.request(currentModel,key,prompt,selected,true,selected!=null);
                runOnUiThread(()->{
                    if(closed||id!=generation)return;AssistantBridge.setAiBusy(false);show(r.text);suggestion=r.suggestion;
                    if(!suggestion.isEmpty()){suggestionButton.setText("Suggestion : "+suggestion);suggestionButton.setVisibility(View.VISIBLE);}
                });
            }catch(Exception e){
                runOnUiThread(()->{if(!closed&&id==generation){AssistantBridge.setAiBusy(false);show(e instanceof IOException && e.getMessage()!=null && (e.getMessage().startsWith("Quota")||e.getMessage().startsWith("Clé")||e.getMessage().startsWith("Modèle")||e.getMessage().startsWith("Service"))?e.getMessage():"Connexion Gemini impossible. Le mode local reste disponible.");}});
            }finally{if(selected!=null)Arrays.fill(selected,(byte)0);}
        });
    }
    private void confirmSuggestion(){
        String s=suggestion;
        if(!AssistantPolicy.canApplySuggestion(s,true))return;
        new AlertDialog.Builder(this).setTitle("Exécuter cette suggestion locale ?").setMessage(s)
            .setNegativeButton("Annuler",null).setPositiveButton("Confirmer",(d,w)->submitLocal(s)).show();
    }
    private void cancelNetwork(){generation++;AssistantBridge.setAiBusy(false);if(client!=null){client.cancel();client=null;}if(job!=null){job.cancel(true);job=null;}suggestion="";if(suggestionButton!=null)suggestionButton.setVisibility(View.GONE);}
    private void cancelCurrent(){
        cancelNetwork();stopVoice();if(tts!=null)tts.stop();clearImage();
        if(AssistantCaptureService.isActive())stopService(new Intent(this,AssistantCaptureService.class));
        AssistantCaptureService.clearPending();show("Assistant arrêté.");
    }
    private void speak(){
        if(!ttsReady||tts==null){show("Voix française hors ligne indisponible sur cet appareil.");return;}
        if(!response.isEmpty())tts.speak(response.substring(0,Math.min(response.length(),3500)),TextToSpeech.QUEUE_FLUSH,null,"assistant-result");
    }
    private void askCapture(){
        if(AssistantBridge.recordingActive()||AssistantCaptureService.isActive()){show("Une capture est déjà en cours. Arrête-la d’abord.");return;}
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY);return;
        }
        new AlertDialog.Builder(this).setTitle("Partager l’écran une fois")
            .setMessage("Android te demandera quel écran partager. Une image sera capturée puis proposée en aperçu. Rien ne sera envoyé. Évite les écrans confidentiels.")
            .setNegativeButton("Annuler",null).setPositiveButton("Continuer",(d,w)->{
                try{startActivityForResult(getSystemService(MediaProjectionManager.class).createScreenCaptureIntent(),CAPTURE);}
                catch(Exception e){show("Partage d’écran indisponible.");}
            }).show();
    }
    @Override protected void onActivityResult(int request,int resultCode,Intent data){
        super.onActivityResult(request,resultCode,data);
        if(resultCode!=RESULT_OK||data==null){show("Action annulée.");return;}
        try {
            if(request==CAPTURE){
                if(!AssistantPolicy.canCapture(true,AssistantCaptureService.isActive()||AssistantBridge.recordingActive())){show("Une capture est déjà active.");return;}
                clearImage();Intent i=new Intent(this,AssistantCaptureService.class).setAction(AssistantCaptureService.START).putExtra(AssistantCaptureService.DATA,data).putExtra(AssistantCaptureService.CODE,resultCode);
                capturePending=true;startForegroundService(i);show("Capture programmée. Reviens via la notification.");
                moveTaskToBack(true);
            } else if(request==IMAGE){
                Uri uri=data.getData();if(uri!=null)loadImage(uri);
            } else if(request==FILE){
                Uri uri=data.getData();if(uri!=null){
                    Intent i=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,getContentResolver().getType(uri)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    startActivity(Intent.createChooser(i,"Ouvrir le fichier choisi"));show("Ouverture du fichier choisi demandée, sans modifier son contenu.");
                }
            } else if(request==SPEECH){
                ArrayList<String> values=data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
                if(values!=null&&!values.isEmpty()){input.setText(values.get(0));show("Dictée prête. Vérifie le texte avant de lancer une commande.");}
            }
        }catch(Exception e){show("Cette action n’a pas abouti.");}
    }
    private void loadImage(Uri uri) throws IOException {
        BitmapFactory.Options bounds=new BitmapFactory.Options();bounds.inJustDecodeBounds=true;
        try(InputStream s=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(s,null,bounds);}
        if(bounds.outWidth<=0||bounds.outHeight<=0||bounds.outWidth>20000||bounds.outHeight>20000)throw new IOException("Format image indisponible");
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=1;while(Math.max(bounds.outWidth,bounds.outHeight)/opts.inSampleSize>1600)opts.inSampleSize*=2;
        Bitmap b;try(InputStream s=getContentResolver().openInputStream(uri)){b=BitmapFactory.decodeStream(s,null,opts);}
        if(b==null)throw new IOException("Image inaccessible");
        try(ByteArrayOutputStream out=new ByteArrayOutputStream()){
            b.compress(Bitmap.CompressFormat.JPEG,75,out);byte[] v=out.toByteArray();if(v.length>AssistantPolicy.MAX_IMAGE_BYTES)throw new IOException("Image trop volumineuse");
            setImage(v);
        }finally{b.recycle();}
    }
    private void setImage(byte[] v){
        clearImage();image=v;preview.setImageBitmap(BitmapFactory.decodeByteArray(v,0,v.length));preview.setVisibility(View.VISIBLE);
        show("Image prête. Vérifie-la avant une éventuelle transmission à Gemini.");
    }
    private void clearImage(){if(image!=null){Arrays.fill(image,(byte)0);image=null;}if(preview!=null){preview.setImageDrawable(null);preview.setVisibility(View.GONE);}}
    @Override protected void onResume(){
        super.onResume();if(result==null)return;
        byte[] captured=AssistantCaptureService.takeImage();String msg=AssistantCaptureService.takeOutcome();
        if(captured!=null){capturePending=false;setImage(captured);}else if(!msg.isEmpty()){capturePending=false;show(msg);}
    }
    @Override protected void onStop(){stopVoice();if(tts!=null)tts.stop();super.onStop();}
    @Override protected void onDestroy(){
        closed=true;cancelNetwork();stopVoice();if(tts!=null){tts.stop();tts.shutdown();}clearImage();
        if(!capturePending){AssistantCaptureService.clearPending();}
        if(executor!=null)executor.shutdownNow();super.onDestroy();
    }
}
