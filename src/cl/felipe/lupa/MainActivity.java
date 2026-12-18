package cl.felipe.lupa;

import android.Manifest;
import android.app.*;
import android.app.role.RoleManager;
import android.content.*;
import android.content.pm.*;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.*;
import android.net.Uri;
import android.os.*;
import android.provider.*;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.*;
import java.text.Normalizer;
import java.util.*;
import java.util.concurrent.*;
import java.util.regex.*;
import org.json.*;

/** Local search with explicit Manga Blossom lookup. */
public final class MainActivity extends Activity {
    static final int CONTACTS_REQUEST=11, TREE_REQUEST=12, ASSISTANT_REQUEST=13, VOICE_REQUEST=14;
    static final String CHATGPT_PACKAGE="com.openai.chatgpt", WHATSAPP_PACKAGE="com.whatsapp";
    final Handler main=new Handler(Looper.getMainLooper());
    final ExecutorService worker=Executors.newFixedThreadPool(2);
    volatile List<Entry> apps=Collections.emptyList(), contacts=Collections.emptyList(), files=Collections.emptyList();
    volatile boolean destroyed=false, indexing=false, contactsLoading=false;
    boolean contactsAllowedBefore=false;
    volatile String fileStatus="Elige carpetas en Ajustes para buscar archivos.", contactStatus="Activa contactos en Ajustes para incluirlos.";
    int generation=0;
    int surface, text, muted, primary, container, outline;
    boolean darkTheme;
    java.util.function.Consumer<Boolean> blurListener;
    Blossom blossom;
    EditText search;
    LinearLayout root, actions;
    TextView summary;
    int maxPanelHeight;
    ListView list;
    ResultAdapter adapter;
    String lastQuery="";
    final ArrayList<Entry> visible=new ArrayList<>();
    SharedPreferences prefs;
    Runnable pending;

    static final class Entry {
        final int kind; // 0 app, 1 contact, 2 file, 3 WhatsApp contact, 4 manga
        final String label, detail, target, normalized, whatsappTarget;
        final ComponentName component;
        Entry(int k,String l,String d,String t,ComponentName c){this(k,l,d,t,c,null);}
        Entry(int k,String l,String d,String t,ComponentName c,String w){kind=k;label=l;detail=d;target=t;component=c;whatsappTarget=w;normalized=normalize(l+" "+(k==0?t:d)+(w==null?"":" WhatsApp"));}
    }
    static String normalize(String value){
        return Normalizer.normalize(value==null?"":value,Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).trim();
    }
    int dp(float v){return (int)(getResources().getDisplayMetrics().density*v+0.5f);}
    void post(Runnable r){main.post(()->{if(!destroyed&&!isFinishing())r.run();});}

    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        prefs=getSharedPreferences("lupa",MODE_PRIVATE);
        boolean dark=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        darkTheme=dark;
        surface=Color.parseColor(dark?"#242424":"#F5F5F5");
        text=Color.parseColor(dark?"#FAFAFA":"#191919");
        muted=Color.parseColor(dark?"#E0E0E0":"#353535");
        primary=text;
        container=dark?0x18FFFFFF:0x10000000;
        outline=Color.parseColor(dark?"#526079":"#8190A8");
        getWindow().setDecorFitsSystemWindows(false);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        blossom=new Blossom(this);
        buildUI();
        if(Build.VERSION.SDK_INT>=31){
            blurListener=enabled->{if(!destroyed)updateGlass(enabled);};
            getWindowManager().addCrossWindowBlurEnabledListener(getMainExecutor(),blurListener);
            updateGlass(getWindowManager().isCrossWindowBlurEnabled());
        }
        if(android.animation.ValueAnimator.areAnimatorsEnabled()){
            root.setAlpha(0.55f);root.setTranslationY(-dp(10));
            root.animate().alpha(1f).translationY(0).setDuration(240).setInterpolator(new android.view.animation.DecelerateInterpolator(2f)).start();
        }
        getWindow().getInsetsController().setSystemBarsAppearance(dark?0:WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        if(state!=null){search.setText(state.getString("query",""));}
        else if(getIntent().hasExtra(SearchManager.QUERY))search.setText(getIntent().getStringExtra(SearchManager.QUERY));
        worker.execute(this::loadApps);
        contactsAllowedBefore=hasContacts();
        if(contactsAllowedBefore)loadContacts();
        worker.execute(()->{loadFileCache();post(this::refresh);scanFiles();});
        root.requestFocus();
    }
    @Override public void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);String query=intent.getStringExtra(SearchManager.QUERY);search.setText(query==null?"":query);search.clearFocus();root.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(),0);}
    @Override public void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("query",search.getText().toString());}
    @Override public void onResume(){super.onResume();if(search==null)return;boolean allowed=hasContacts();if(!allowed){contacts=Collections.emptyList();if(contactsAllowedBefore)contactStatus="Contactos sin permiso. Puedes activarlos en Ajustes de Android.";}else if(!contactsAllowedBefore&&!contactsLoading)loadContacts();contactsAllowedBefore=allowed;refresh();}
    @Override public void onDestroy(){if(Build.VERSION.SDK_INT>=31&&blurListener!=null)getWindowManager().removeCrossWindowBlurEnabledListener(blurListener);destroyed=true;generation++;main.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy();}

    TextView label(String value,int size,int color){TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    GradientDrawable background(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    Drawable touchSurface(int color,int radius){
        return new RippleDrawable(android.content.res.ColorStateList.valueOf(darkTheme?0x24FFFFFF:0x18000000),background(color,radius),background(Color.WHITE,radius));
    }
    void updateGlass(boolean blur){
        if(Build.VERSION.SDK_INT>=31){
            WindowManager.LayoutParams attrs=getWindow().getAttributes();
            attrs.setBlurBehindRadius(blur?dp(20):0);attrs.dimAmount=blur?0.02f:0.10f;
            getWindow().setAttributes(attrs);
            if(blur)getWindow().addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND);
        }
        int top=darkTheme?(blur?0x99202020:0xED242424):(blur?0xB3FFFFFF:0xF2FFFFFF);
        int bottom=darkTheme?(blur?0xB3181818:0xED202020):(blur?0x99FFFFFF:0xF2F5F5F5);
        GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{top,bottom});
        glass.setCornerRadius(dp(32));root.setBackground(glass);
    }
    Button button(String title){Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setTextSize(14);b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));b.setMinHeight(dp(48));b.setMinimumHeight(dp(48));b.setTextColor(primary);b.setBackground(touchSurface(container,18));b.setBackgroundTintList(null);b.setStateListAnimator(null);b.setElevation(0);b.setPadding(dp(16),0,dp(16),0);return b;}
    void buildUI(){
        FrameLayout backdrop=new FrameLayout(this);backdrop.setBackgroundColor(Color.TRANSPARENT);backdrop.setOnClickListener(v->finish());
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackground(background((surface&0x00FFFFFF)|0xF2000000,28));root.setElevation(dp(18));root.setClipToOutline(true);root.setClickable(true);root.setFocusableInTouchMode(true);
        root.setPadding(dp(8),dp(8),dp(8),dp(8));updateGlass(false);maxPanelHeight=dp(560);
        FrameLayout.LayoutParams panel=new FrameLayout.LayoutParams(-1,dp(64),Gravity.TOP|Gravity.CENTER_HORIZONTAL);panel.leftMargin=dp(16);panel.rightMargin=dp(16);panel.topMargin=dp(24);backdrop.addView(root,panel);setContentView(backdrop);
        backdrop.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());android.graphics.Insets ime=insets.getInsets(WindowInsets.Type.ime());int available=getResources().getDisplayMetrics().heightPixels-bars.top-Math.max(bars.bottom,ime.bottom);FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)root.getLayoutParams();p.width=Math.min(dp(600),getResources().getDisplayMetrics().widthPixels-bars.left-bars.right-dp(32));p.topMargin=bars.top+dp(20);maxPanelHeight=Math.max(dp(64),Math.min(dp(560),available-dp(40)));root.setLayoutParams(p);resizePanel();return insets;});
        LinearLayout input=new LinearLayout(this);input.setGravity(Gravity.CENTER_VERTICAL);input.setPadding(0,0,0,0);
        ImageButton magnifier=new ImageButton(this);magnifier.setImageDrawable(new Symbol("search",primary));magnifier.setBackground(touchSurface(Color.TRANSPARENT,24));magnifier.setContentDescription("Buscar. Mantén pulsado para abrir ajustes");magnifier.setOnClickListener(v->{search.requestFocus();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).showSoftInput(search,InputMethodManager.SHOW_IMPLICIT);});magnifier.setOnLongClickListener(v->{showSettings();return true;});input.addView(magnifier,new LinearLayout.LayoutParams(dp(48),dp(48)));
        search=new EditText(this);search.setSingleLine(true);search.setTextSize(19);search.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));search.setLetterSpacing(-0.015f);search.setTextColor(text);search.setHintTextColor(muted);search.setHint("Buscar");search.setBackgroundColor(Color.TRANSPARENT);search.setPadding(dp(4),dp(6),dp(4),dp(6));search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);search.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);input.addView(search,new LinearLayout.LayoutParams(0,dp(48),1));
        ImageButton clear=new ImageButton(this);clear.setImageDrawable(new Symbol("close",muted));clear.setBackground(touchSurface(Color.TRANSPARENT,24));clear.setContentDescription("Borrar búsqueda");clear.setVisibility(View.GONE);clear.setOnClickListener(v->search.setText(""));input.addView(clear,new LinearLayout.LayoutParams(dp(48),dp(48)));
        ImageButton voice=new ImageButton(this);voice.setImageDrawable(new Symbol("mic",primary));voice.setBackground(touchSurface(Color.TRANSPARENT,24));voice.setContentDescription("Buscar o ejecutar por voz");voice.setOnClickListener(v->startVoice());input.addView(voice,new LinearLayout.LayoutParams(dp(48),dp(48)));
        ImageButton chat=new ImageButton(this);chat.setBackground(touchSurface(Color.TRANSPARENT,24));chat.setBackgroundTintList(null);chat.setPadding(dp(11),dp(11),dp(11),dp(11));chat.setContentDescription("Abrir ChatGPT");chat.setImageResource(R.drawable.openai_mark);chat.setImageTintList(android.content.res.ColorStateList.valueOf(primary));chat.setOnClickListener(v->openChatGPT());input.addView(chat,new LinearLayout.LayoutParams(dp(48),dp(48)));root.addView(input);
        actions=new LinearLayout(this);actions.setOrientation(LinearLayout.HORIZONTAL);actions.setPadding(dp(4),dp(8),dp(4),dp(8));
        Button web=button("Internet");web.setCompoundDrawablesWithIntrinsicBounds(new Symbol("web",primary),null,null,null);web.setCompoundDrawablePadding(dp(8));web.setOnClickListener(v->external(false));
        Button youtube=button("YouTube");youtube.setCompoundDrawablesWithIntrinsicBounds(new Symbol("play",primary),null,null,null);youtube.setCompoundDrawablePadding(dp(8));youtube.setOnClickListener(v->external(true));
        LinearLayout.LayoutParams webSize=new LinearLayout.LayoutParams(0,dp(48),1);webSize.rightMargin=dp(4);actions.addView(web,webSize);LinearLayout.LayoutParams tubeSize=new LinearLayout.LayoutParams(0,dp(48),1);tubeSize.leftMargin=dp(4);actions.addView(youtube,tubeSize);
        Button manga=button("Manga");
        manga.setContentDescription("Buscar en Manga Blossom");
        manga.setCompoundDrawablesWithIntrinsicBounds(new Symbol("book",primary),null,null,null);
        manga.setOnClickListener(v->lookupManga(manga));
        LinearLayout.LayoutParams mangaSize=new LinearLayout.LayoutParams(0,dp(48),1);
        mangaSize.leftMargin=dp(8);
        actions.addView(manga,mangaSize);
        for(Button b:new Button[]{web,youtube,manga}){
            b.setMinWidth(0);b.setMinimumWidth(0);b.setSingleLine();
            b.setPadding(dp(5),0,dp(5),0);b.setCompoundDrawablePadding(dp(3));
            if(getResources().getConfiguration().screenWidthDp<380||getResources().getConfiguration().fontScale>1.05f)b.setCompoundDrawables(null,null,null,null);
            b.setAutoSizeTextTypeUniformWithConfiguration(10,14,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        }
        actions.setVisibility(View.GONE);root.addView(actions);
        summary=label("",13,muted);summary.setPadding(dp(12),dp(6),dp(12),dp(6));summary.setMinHeight(dp(44));summary.setVisibility(View.GONE);root.addView(summary);
        list=new ListView(this);list.setDividerHeight(0);list.setSelector(touchSurface(Color.TRANSPARENT,22));list.setDrawSelectorOnTop(true);list.setVerticalScrollBarEnabled(false);list.setClipToPadding(false);list.setPadding(0,0,0,dp(4));list.setVisibility(View.GONE);adapter=new ResultAdapter();list.setAdapter(adapter);list.setOnItemClickListener((parent,view,pos,id)->{if(pos<visible.size())open(visible.get(pos));});root.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){}public void onTextChanged(CharSequence s,int st,int before,int count){generation++;visible.clear();adapter.notifyDataSetChanged();boolean empty=s.toString().trim().isEmpty();clear.setVisibility(empty?View.GONE:View.VISIBLE);actions.setVisibility(empty?View.GONE:View.VISIBLE);list.setVisibility(View.GONE);summary.setVisibility(View.GONE);resizePanel();if(pending!=null)main.removeCallbacks(pending);pending=()->refresh();main.postDelayed(pending,100);}public void afterTextChanged(Editable e){}});
        search.setOnEditorActionListener((v,action,event)->{if(action==EditorInfo.IME_ACTION_SEARCH){Entry exact=blossom.aliases.get(normalize(search.getText().toString()));if(exact!=null){open(exact);return true;}if(pending!=null)main.removeCallbacks(pending);refresh();((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(search.getWindowToken(),0);return true;}return false;});
    }
    void resizePanel(){if(root==null||search==null)return;boolean empty=search.getText().toString().trim().isEmpty();int wanted=dp(64)+(empty?0:dp(64)+(visible.isEmpty()?dp(44):dp(Math.min(5,visible.size())*72+4)));FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)root.getLayoutParams();p.height=Math.min(maxPanelHeight,wanted);root.setLayoutParams(p);}
    void loadApps(){
        ArrayList<Entry> result=new ArrayList<>();
        try {PackageManager pm=getPackageManager();Intent launcher=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);Set<String> seen=new HashSet<>();for(ResolveInfo info:pm.queryIntentActivities(launcher,0)){String pkg=info.activityInfo.packageName;if(pkg.equals(getPackageName())||!seen.add(pkg))continue;result.add(new Entry(0,info.loadLabel(pm).toString(),"Aplicación",pkg,new ComponentName(pkg,info.activityInfo.name)));}result.sort(Comparator.comparing(e->normalize(e.label)));apps=Collections.unmodifiableList(result);post(this::refresh);}catch(Exception e){post(()->summary.setText("No se pudieron cargar las apps. Vuelve a abrir Lupa."));}
    }
    boolean hasContacts(){return checkSelfPermission(Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED;}
    static final String WHATSAPP_PROFILE="vnd.android.cursor.item/vnd.com.whatsapp.profile";
    static String whatsappChatLink(String account){
        if(account==null)return null;
        String number=account.trim();int at=number.indexOf('@');
        if(at>=0){String domain=number.substring(at);if(!domain.equals("@s.whatsapp.net")&&!domain.equals("@c.us"))return null;number=number.substring(0,at);}
        number=number.replaceAll("[\\s()+.-]","");
        if(number.startsWith("00"))number=number.substring(2);
        return number.matches("[1-9][0-9]{6,14}")?"https://wa.me/"+number:null;
    }
    void loadContacts(){
        contactsLoading=true;
        worker.execute(()->{
            ArrayList<Entry> result=new ArrayList<>();
            Map<Long,Integer> byContactId=new HashMap<>();
            try{
                try(Cursor c=getContentResolver().query(ContactsContract.Contacts.CONTENT_URI,new String[]{ContactsContract.Contacts._ID,ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,ContactsContract.Contacts.LOOKUP_KEY},null,null,null)){
                    if(c!=null)while(c.moveToNext()){
                        String name=c.getString(1);if(name==null||name.trim().isEmpty())continue;
                        Uri uri=ContactsContract.Contacts.getLookupUri(c.getLong(0),c.getString(2));
                        if(uri!=null){byContactId.put(c.getLong(0),result.size());result.add(new Entry(1,name,"Contacto",uri.toString(),null));}
                    }
                }
                int localCount=result.size(), whatsappCount=0;
                boolean whatsappRead=true;
                Set<Long> seen=new HashSet<>();
                try(Cursor c=getContentResolver().query(ContactsContract.Data.CONTENT_URI,new String[]{ContactsContract.Data._ID,ContactsContract.Data.DISPLAY_NAME_PRIMARY,ContactsContract.Data.CONTACT_ID,ContactsContract.Data.DATA1},ContactsContract.Data.MIMETYPE+"=?",new String[]{WHATSAPP_PROFILE},null)){
                    if(c==null)whatsappRead=false;
                    else while(c.moveToNext()){
                        String name=c.getString(1),link=whatsappChatLink(c.getString(3));if(name==null||name.trim().isEmpty()||link==null||!seen.add(c.getLong(2)))continue;
                        Integer index=byContactId.get(c.getLong(2));
                        if(index!=null){Entry existing=result.get(index);result.set(index,new Entry(1,existing.label,"Contacto · WhatsApp",existing.target,null,link));}
                        else {byContactId.put(c.getLong(2),result.size());result.add(new Entry(1,name,"Contacto · WhatsApp",ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI,c.getLong(2)).toString(),null,link));}
                        whatsappCount++;
                    }
                }catch(Exception e){whatsappRead=false;}
                contacts=Collections.unmodifiableList(result);
                contactStatus=localCount+" contactos · "+(whatsappRead?whatsappCount+" de WhatsApp sincronizados.":"WhatsApp no disponible en la agenda.");
            }catch(Exception e){contacts=Collections.emptyList();contactStatus="No se pudieron leer los contactos. Revisa el permiso.";}
            finally{contactsLoading=false;post(this::refresh);}
        });
    }
    void refresh(){
        if(destroyed)return;String raw=search.getText().toString().trim();String query=normalize(raw);lastQuery=query;actions.setVisibility(query.isEmpty()?View.GONE:View.VISIBLE);int ticket=++generation;
        final List<Entry> a=apps,c=hasContacts()?contacts:Collections.emptyList(),f=files;
        worker.execute(()->{ArrayList<Entry> found=new ArrayList<>();if(!query.isEmpty()){addMatches(found,a,query);addMatches(found,c,query);addMatches(found,f,query);addMatches(found,blossom.titles,query);found.sort(Comparator.comparingInt((Entry e)->rank(e,query)).thenComparing(e->normalize(e.label)));}int count=found.size();if(found.size()>80)found.subList(80,found.size()).clear();post(()->{if(ticket!=generation)return;visible.clear();visible.addAll(found);adapter.notifyDataSetChanged();boolean empty=query.isEmpty();list.setVisibility(!empty&&count>0?View.VISIBLE:View.GONE);summary.setVisibility(!empty&&count==0?View.VISIBLE:View.GONE);if(!empty&&count==0)summary.setText("Sin resultados en el teléfono");resizePanel();});});
    }
    static int rank(Entry e,String q){String n=normalize(e.label);return (n.equals(q)?0:n.startsWith(q)?10:n.contains(q)?20:30)+e.kind;}
    static void addMatches(List<Entry> result,List<Entry> source,String query){String[] words=query.split("\\s+");for(Entry e:source){boolean ok=true;for(String word:words)if(!e.normalized.contains(word)){ok=false;break;}if(ok)result.add(e);}}
    void external(boolean youtube){String q=search.getText().toString().trim();if(q.isEmpty()){search.requestFocus();return;}Uri uri=Uri.parse(youtube?"https://www.youtube.com/results":"https://www.google.com/search").buildUpon().appendQueryParameter(youtube?"search_query":"q",q).build();Intent intent=new Intent(Intent.ACTION_VIEW,uri);if(youtube){intent.setPackage("com.google.android.youtube");try{startActivity(intent);finish();return;}catch(ActivityNotFoundException ignored){intent.setPackage(null);}}try{startActivity(intent);finish();}catch(Exception e){message("No hay una app disponible para abrir esta búsqueda.");}}
    void openChatGPT(){
        Intent intent=getPackageManager().getLaunchIntentForPackage("com.openai.chatgpt");
        if(intent==null){message("ChatGPT no está instalado.");return;}
        try{startActivity(intent);finish();}catch(ActivityNotFoundException error){message("No se pudo abrir ChatGPT.");}
    }
    String voiceCommand(String spoken){
        Matcher wake=Pattern.compile("^\\s*(?:oye\\s+)?jarvis\\b[\\s,;:.!?¡¿-]*",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(spoken==null?"":spoken);
        return wake.find()?spoken.substring(wake.end()).trim():null;
    }
    String voiceWords(String value){return normalize(value).replaceAll("[^\\p{L}\\p{N}]"," ");}
    void handleVoice(String spoken){
        String command=voiceCommand(spoken);
        if(command==null){search.setText(spoken);search.setSelection(search.length());return;}
        if(command.isEmpty()){message("Di Jarvis y luego una pregunta o una accion.");return;}
        String words=voiceWords(command);
        Matcher whatsapp=Pattern.compile("^(?:manda|mandame|envia|enviame|enviale|escribe|dile)\\s+(?:un\\s+)?(?:mensaje(?:\\s+de\\s+whatsapp)?|whatsapp)(?:\\s+(?:por|en)\\s+whatsapp)?\\s+(?:a|para)\\s+(.+?)(?:\\s+(?:por|en)\\s+whatsapp)?\\s+(?:diciendo|que\\s+diga|con\\s+el\\s+mensaje)\\s+(.+)$").matcher(words);
        if(whatsapp.matches()){
            prepareVoiceWhatsApp(command.substring(whatsapp.start(1),whatsapp.end(1)).trim(),command.substring(whatsapp.start(2),whatsapp.end(2)).trim());return;
        }
        if(words.matches("^(?:manda|mandame|envia|enviame|escribe|dile)\\b.*\\bwhatsapp\\b.*")){
            message("Para preparar un mensaje di: Jarvis, manda un mensaje por WhatsApp a [contacto] diciendo [mensaje].");return;
        }
        if(words.matches("^(?:busca|buscar)\\s+(?:en\\s+)?(?:internet|google|la web)\\s+.+")){
            String query=command.replaceFirst("(?iu)^\\s*(?:busca|buscar)\\s+(?:en\\s+)?(?:internet|google|la web)\\s+","").trim();
            search.setText(query);external(false);return;
        }
        if(words.matches("^(?:busca|buscar)\\s+(?:en\\s+)?youtube\\s+.+")){
            String query=command.replaceFirst("(?iu)^\\s*(?:busca|buscar)\\s+(?:en\\s+)?youtube\\s+","").trim();
            search.setText(query);external(true);return;
        }
        if(words.equals("abre chatgpt")||words.equals("abrir chatgpt")||words.equals("inicia chatgpt")||words.equals("abre la aplicacion chatgpt")){openChatGPT();return;}
        String prompt=chatPrompt(command,words);
        if(prompt!=null){openChatGPTWithPrompt(prompt);return;}
        Matcher open=Pattern.compile("^(?:abre|abrir|inicia|iniciar|ejecuta|ejecutar)\\s+(?:la\\s+)?(?:app\\s+de\\s+|aplicacion\\s+de\\s+|app\\s+|aplicacion\\s+)?(.+)$").matcher(words);
        if(open.matches()){openVoiceApp(command.substring(open.start(1),open.end(1)).trim());return;}
        openChatGPTWithPrompt(command);
    }
    String chatPrompt(String command,String words){
        Matcher m=Pattern.compile("^(?:pregunta(?:le)?\\s+(?:a|en)\\s+chatgpt|consulta(?:le)?\\s+(?:a|en)?\\s*chatgpt|busca(?:r)?\\s+en\\s+chatgpt|chatgpt)\\s+(.+)$").matcher(words);
        if(m.matches())return command.substring(m.start(1),m.end(1)).trim();
        m=Pattern.compile("^abre\\s+chatgpt\\s+y\\s+(?:pregunta|consulta|busca)\\s+(.+)$").matcher(words);
        if(m.matches())return command.substring(m.start(1),m.end(1)).trim();
        return null;
    }
    void openChatGPTWithPrompt(String prompt){
        String question=prompt==null?"":prompt.trim();if(question.isEmpty()){openChatGPT();return;}
        Intent share=new Intent(Intent.ACTION_SEND);share.setType("text/plain");share.putExtra(Intent.EXTRA_TEXT,question);share.setPackage(CHATGPT_PACKAGE);
        try{if(share.resolveActivity(getPackageManager())!=null){startActivity(share);finish();return;}}catch(Exception ignored){}
        android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
        if(clipboard!=null)clipboard.setPrimaryClip(ClipData.newPlainText("Pregunta para ChatGPT",question));
        Intent launch=getPackageManager().getLaunchIntentForPackage(CHATGPT_PACKAGE);
        if(launch==null){message("ChatGPT no esta instalado. La pregunta quedo copiada para usarla despues.");return;}
        try{startActivity(launch);Toast.makeText(this,"Pregunta copiada. Pegala en ChatGPT.",Toast.LENGTH_LONG).show();finish();}
        catch(ActivityNotFoundException error){message("No se pudo abrir ChatGPT; la pregunta quedo copiada.");}
    }
    void openVoiceApp(String spokenName){
        String wanted=voiceWords(spokenName).trim();ArrayList<Entry> matches=new ArrayList<>();
        for(Entry app:apps){String name=voiceWords(app.label).trim();if(name.equals(wanted))matches.add(app);}
        if(matches.isEmpty())for(Entry app:apps){String name=voiceWords(app.label).trim();if(name.startsWith(wanted)||name.contains(wanted))matches.add(app);}
        if(matches.size()==1){open(matches.get(0));return;}
        if(matches.isEmpty()){message("No encontre una aplicacion llamada: "+spokenName);return;}
        String[] labels=new String[matches.size()];for(int i=0;i<labels.length;i++)labels[i]=matches.get(i).label;
        new AlertDialog.Builder(this).setTitle("Elige una aplicacion").setItems(labels,(d,i)->open(matches.get(i))).setNegativeButton("Cancelar",null).show();
    }
    void prepareVoiceWhatsApp(String spokenName,String body){
        if(!hasContacts()){message("Activa Contactos en Ajustes de Lupa para elegir a quien escribir.");return;}
        String wanted=voiceWords(spokenName).trim();ArrayList<Entry> matches=new ArrayList<>();
        for(Entry contact:contacts)if(contact.kind==1&&contact.whatsappTarget!=null&&voiceWords(contact.label).trim().equals(wanted))matches.add(contact);
        if(matches.isEmpty()){message("No encontre un contacto de WhatsApp que coincida exactamente con: "+spokenName);return;}
        if(matches.size()==1){confirmVoiceWhatsApp(matches.get(0),body);return;}
        String[] labels=new String[matches.size()];for(int i=0;i<labels.length;i++)labels[i]=matches.get(i).label+" · "+whatsappLastDigits(matches.get(i).whatsappTarget);
        new AlertDialog.Builder(this).setTitle("A cual contacto?").setItems(labels,(d,i)->confirmVoiceWhatsApp(matches.get(i),body)).setNegativeButton("Cancelar",null).show();
    }
    String whatsappLastDigits(String link){String number=Uri.parse(link).getLastPathSegment();return number==null?"WhatsApp":"••"+(number.length()>4?number.substring(number.length()-4):number);}
    void confirmVoiceWhatsApp(Entry contact,String body){
        new AlertDialog.Builder(this).setTitle("Revisa el mensaje").setMessage("Destinatario: "+contact.label+" ("+whatsappLastDigits(contact.whatsappTarget)+")\n\n"+body+"\n\nWhatsApp abrira el mensaje preparado. Toca Enviar alli para mandarlo.").setPositiveButton("Abrir WhatsApp",(d,w)->{
            Uri uri=Uri.parse(contact.whatsappTarget).buildUpon().appendQueryParameter("text",body).build();Intent intent=new Intent(Intent.ACTION_VIEW,uri).setPackage(WHATSAPP_PACKAGE);
            try{startActivity(intent);finish();}catch(Exception error){message("No se pudo abrir WhatsApp. Revisa que este instalado y que el contacto este sincronizado.");}
        }).setNegativeButton("Cancelar",null).show();
    }
    void startVoice(){
        Intent intent=new Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL,android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT,"Di Jarvis y tu pregunta o accion, o dicta una busqueda");
        try{startActivityForResult(intent,VOICE_REQUEST);}catch(ActivityNotFoundException error){message("No hay reconocimiento de voz disponible. Activa un servicio de voz o usa el micrófono del teclado.");}
    }
    void lookupManga(Button button){
        String q=search.getText().toString().trim();
        if(q.length()<2||q.length()>80){message("Escribe entre 2 y 80 caracteres para buscar un manga.");return;}
        Entry local=blossom.aliases.get(normalize(q));
        if(local!=null){open(local);return;}
        button.setEnabled(false);button.setText("…");
        worker.execute(()->{
            List<Entry> result;
            try{result=blossom.find(q);}catch(Exception error){result=null;}
            final List<Entry> matches=result;
            post(()->{
                button.setEnabled(true);button.setText("Manga");
                if(!hasWindowFocus()||!q.equals(search.getText().toString().trim()))return;
                if(matches==null){message("No se pudo consultar Manga Blossom. Revisa tu conexión y vuelve a intentarlo.");return;}
                if(matches.isEmpty()){message("Manga Blossom no encontró ese título.");return;}
                Entry exact=null;
                for(Entry e:matches)if(normalize(e.label).equals(normalize(q))){
                    if(exact!=null){exact=null;break;}exact=e;
                }
                if(exact!=null){open(exact);return;}
                String[] names=new String[matches.size()];
                for(int i=0;i<names.length;i++)names[i]=matches.get(i).label;
                new AlertDialog.Builder(this).setTitle("Manga Blossom").setItems(names,(d,i)->open(matches.get(i))).setNegativeButton("Cancelar",null).show();
            });
        });
    }
    void open(Entry e){
        if(e.kind==4){blossom.open(this,e);return;}
        if(e.kind==1&&e.whatsappTarget!=null){
            LinearLayout options=new LinearLayout(this);options.setOrientation(LinearLayout.VERTICAL);
            AlertDialog chooser=new AlertDialog.Builder(this).setTitle(e.label).setView(options).create();
            for(int i=0;i<2;i++){
                final int which=i;
                TextView option=label(i==0?"Contacto":"WhatsApp",16,text);
                option.setPadding(dp(24),0,dp(24),0);
                option.setBackground(touchSurface(Color.TRANSPARENT,0));
                option.setOnClickListener(v->{chooser.dismiss();if(which==0)open(new Entry(1,e.label,"Contacto",e.target,null));else open(new Entry(3,e.label,"WhatsApp",e.whatsappTarget,null));});
                options.addView(option,new LinearLayout.LayoutParams(-1,dp(56)));
            }
            chooser.setOnShowListener(v->{if(chooser.getWindow()!=null)chooser.getWindow().setBackgroundDrawable(background(surface,32));});
            chooser.show();return;
        }
        try{Intent intent;if(e.kind==0)intent=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(e.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);else {intent=new Intent(Intent.ACTION_VIEW,Uri.parse(e.target));if(e.kind==3){intent.setPackage("com.whatsapp");}if(e.kind==2){intent.setDataAndType(Uri.parse(e.target),e.detail.isEmpty()?"*/*":e.detail);intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);}}startActivity(intent);finish();}catch(Exception error){message(e.kind==3?"No se pudo abrir el chat. Revisa que WhatsApp esté instalado y actualiza los contactos desde Ajustes de Lupa.":e.kind==2?"No se pudo abrir el archivo. Puede haberse movido o faltar una app compatible.":"No se pudo abrir este resultado. Actualiza el índice en Ajustes.");}}
    void message(String s){new AlertDialog.Builder(this).setMessage(s).setPositiveButton("Entendido",null).show();}

    void showSettings(){
        LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(24),dp(4),dp(24),dp(12));ScrollView scroll=new ScrollView(this);scroll.addView(body);
        TextView description=label("Busca aquí. Abre lo que necesitas.",18,text);description.setPadding(0,dp(6),0,dp(14));body.addView(description);
        addSetting(body,"Usar Lupa con Encendido","Elige Lupa como asistente digital. El gesto del botón debe estar activado en HyperOS.",this::chooseAssistant);
        addSetting(body,hasContacts()?"Contactos activados":"Incluir contactos",hasContacts()?contactStatus+" Puedes retirar el permiso desde los ajustes de Android.":"Permite buscar nombres y abrir su ficha. No se suben a Internet.",()->{if(hasContacts())startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));else requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},CONTACTS_REQUEST);});
        addSetting(body,"Añadir carpeta de archivos",fileStatus+" Elige una carpeta concreta; Android puede impedir seleccionar la raíz o Descargas.",this::chooseFolder);
        addSetting(body,"Actualizar resultados",indexing?"Ya se están actualizando los archivos.":"Vuelve a leer apps, contactos y carpetas autorizadas.",()->{worker.execute(this::loadApps);if(hasContacts())loadContacts();worker.execute(this::scanFiles);});
        addSetting(body,"Administrar carpetas",prefs.getStringSet("trees",Collections.emptySet()).size()+" carpetas autorizadas. Puedes retirar accesos y borrar su índice local.",this::manageFolders);
        TextView privacy=label("La búsqueda local no sale del teléfono. Internet, YouTube y Manga Blossom reciben la consulta solo cuando pulsas su botón. No se buscan mensajes, contraseñas ni datos privados de otras apps.",13,muted);privacy.setPadding(0,dp(16),0,dp(4));body.addView(privacy);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Ajustes de Lupa").setView(scroll).setPositiveButton("Cerrar",null).create();
        dialog.setOnShowListener(v->{if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(background(surface,32));});dialog.show();
    }
    void addSetting(LinearLayout body,String title,String detail,Runnable action){Button b=button(title);b.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);b.setOnClickListener(v->{action.run();});body.addView(b,new LinearLayout.LayoutParams(-1,-2));TextView d=label(detail,13,muted);d.setPadding(dp(6),0,dp(6),dp(14));body.addView(d);}
    void chooseAssistant(){try{RoleManager roles=getSystemService(RoleManager.class);if(roles!=null&&roles.isRoleAvailable(RoleManager.ROLE_ASSISTANT)&&!roles.isRoleHeld(RoleManager.ROLE_ASSISTANT)){startActivityForResult(roles.createRequestRoleIntent(RoleManager.ROLE_ASSISTANT),ASSISTANT_REQUEST);return;}startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS));}catch(Exception e){try{startActivity(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));}catch(Exception ignored){message("En Ajustes de Android, busca Asistente digital y selecciona Lupa.");}}}
    void chooseFolder(){try{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION|Intent.FLAG_GRANT_PREFIX_URI_PERMISSION);startActivityForResult(i,TREE_REQUEST);}catch(Exception e){message("No se encontró el selector de carpetas de Android.");}}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){super.onRequestPermissionsResult(request,permissions,grants);if(request==CONTACTS_REQUEST){if(hasContacts())loadContacts();else {contacts=Collections.emptyList();contactStatus="Contactos sin permiso. Puedes activarlos en Ajustes de Android.";refresh();}}}
    @Override public void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(request==VOICE_REQUEST&&result==RESULT_OK&&data!=null){ArrayList<String> spoken=data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);if(spoken!=null&&!spoken.isEmpty()&&spoken.get(0)!=null){handleVoice(spoken.get(0));}return;}if(request==TREE_REQUEST&&result==RESULT_OK&&data!=null&&data.getData()!=null){Uri tree=data.getData();try{getContentResolver().takePersistableUriPermission(tree,data.getFlags()&Intent.FLAG_GRANT_READ_URI_PERMISSION);Set<String> trees=new HashSet<>(prefs.getStringSet("trees",Collections.emptySet()));trees.add(tree.toString());prefs.edit().putStringSet("trees",trees).apply();worker.execute(this::scanFiles);}catch(Exception e){message("No se pudo conservar el acceso. Elige la carpeta otra vez.");}}}
    void manageFolders(){Set<String> saved=prefs.getStringSet("trees",Collections.emptySet());if(saved.isEmpty()){message("Todavía no has añadido carpetas.");return;}ArrayList<String> uris=new ArrayList<>(saved);String[] names=new String[uris.size()];for(int i=0;i<names.length;i++){try{names[i]=Uri.decode(DocumentsContract.getTreeDocumentId(Uri.parse(uris.get(i))));}catch(Exception e){names[i]="Carpeta "+(i+1);}}new AlertDialog.Builder(this).setTitle("Retirar una carpeta").setItems(names,(d,n)->{String removed=uris.get(n);Set<String> next=new HashSet<>(prefs.getStringSet("trees",Collections.emptySet()));next.remove(removed);prefs.edit().putStringSet("trees",next).apply();try{getContentResolver().releasePersistableUriPermission(Uri.parse(removed),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}files=Collections.emptyList();new File(getFilesDir(),"file-index.json").delete();refresh();worker.execute(this::scanFiles);}).setNegativeButton("Cancelar",null).show();}
    void loadFileCache(){try{File cache=new File(getFilesDir(),"file-index.json");if(!cache.exists())return;StringBuilder content=new StringBuilder();try(Reader reader=new InputStreamReader(new FileInputStream(cache),"UTF-8")){char[] buf=new char[8192];int n;while((n=reader.read(buf))!=-1)content.append(buf,0,n);}JSONArray data=new JSONArray(content.toString());ArrayList<Entry> out=new ArrayList<>();for(int i=0;i<data.length();i++){JSONArray e=data.getJSONArray(i);out.add(new Entry(2,e.getString(0),e.getString(1),e.getString(2),null));}files=out;fileStatus=files.size()+" archivos en el índice local.";}catch(Exception ignored){fileStatus="Elige carpetas para actualizar el índice de archivos.";}}
    synchronized void scanFiles(){
        if(destroyed)return;indexing=true;post(this::refresh);ArrayList<Entry> out=new ArrayList<>();Set<String> trees=new HashSet<>(prefs.getStringSet("trees",Collections.emptySet()));int failures=0;long deadline=SystemClock.elapsedRealtime()+60000;boolean capped=false;
        for(String item:trees){if(destroyed||Thread.currentThread().isInterrupted())break;try{Uri tree=Uri.parse(item);ArrayDeque<String> queue=new ArrayDeque<>();Set<String> seen=new HashSet<>();queue.add(DocumentsContract.getTreeDocumentId(tree));while(!queue.isEmpty()){if(destroyed||Thread.currentThread().isInterrupted())return;if(out.size()>=30000||SystemClock.elapsedRealtime()>deadline){capped=true;break;}String id=queue.remove();if(!seen.add(id))continue;Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);try(Cursor c=getContentResolver().query(children,new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE},null,null,null)){if(c==null){failures++;continue;}while(c.moveToNext()){String doc=c.getString(0),name=c.getString(1),mime=c.getString(2);if(DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)){queue.add(doc);continue;}if(out.size()>=30000){capped=true;break;}if(name!=null)out.add(new Entry(2,name,mime==null?"application/octet-stream":mime,DocumentsContract.buildDocumentUriUsingTree(tree,doc).toString(),null));}}}}catch(Exception e){failures++;}}
        if(destroyed)return;if(!trees.equals(prefs.getStringSet("trees",Collections.emptySet()))){indexing=false;return;}files=Collections.unmodifiableList(out);fileStatus=trees.isEmpty()?"Elige carpetas en Ajustes para buscar archivos.":out.size()+" archivos disponibles"+(capped?" · índice parcial (límite alcanzado)":"")+(failures>0?" · algunas carpetas no se pudieron leer":"")+".";
        try{JSONArray array=new JSONArray();for(Entry e:out)array.put(new JSONArray().put(e.label).put(e.detail).put(e.target));File tmp=new File(getFilesDir(),"file-index.tmp");try(Writer writer=new OutputStreamWriter(new FileOutputStream(tmp),"UTF-8")){writer.write(array.toString());}File dest=new File(getFilesDir(),"file-index.json");if(!tmp.renameTo(dest)){dest.delete();tmp.renameTo(dest);}}catch(Exception ignored){}
        indexing=false;post(this::refresh);
    }
    final class ResultAdapter extends BaseAdapter {
        final android.util.LruCache<String,Drawable> icons=new android.util.LruCache<>(70);
        public int getCount(){return visible.size();}public Object getItem(int p){return visible.get(p);}public long getItemId(int p){return p;}
        public View getView(int position,View recycled,android.view.ViewGroup parent){
            LinearLayout row;ImageView icon;TextView name,subtitle;
            if(recycled==null){row=new LinearLayout(MainActivity.this);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(12),dp(10),dp(12),dp(10));row.setMinimumHeight(dp(72));icon=new ImageView(MainActivity.this);row.addView(icon,new LinearLayout.LayoutParams(dp(40),dp(40)));LinearLayout words=new LinearLayout(MainActivity.this);words.setOrientation(LinearLayout.VERTICAL);words.setPadding(dp(16),0,0,0);name=label("",16,text);name.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);subtitle=label("",12,muted);subtitle.setMaxLines(1);subtitle.setEllipsize(TextUtils.TruncateAt.END);words.addView(name);words.addView(subtitle);row.addView(words,new LinearLayout.LayoutParams(0,-2,1));row.setTag(new View[]{icon,name,subtitle});}else {row=(LinearLayout)recycled;View[] holder=(View[])row.getTag();icon=(ImageView)holder[0];name=(TextView)holder[1];subtitle=(TextView)holder[2];}
            Entry e=visible.get(position);name.setText(e.label);subtitle.setText(e.kind==4?"Manga Blossom · Leer":e.kind==0?"Aplicación":e.kind==1?(e.whatsappTarget==null?"Contacto":"Contacto · WhatsApp"):e.kind==3?"WhatsApp · Abrir chat":"Archivo · "+e.detail);icon.setContentDescription(null);icon.setBackground(background(e.kind==0?Color.TRANSPARENT:container,14));icon.setPadding(e.kind==0?0:dp(10),e.kind==0?0:dp(10),e.kind==0?0:dp(10),e.kind==0?0:dp(10));Drawable image=null;if(e.kind==0){image=icons.get(e.target);if(image==null)try{image=getPackageManager().getActivityIcon(e.component);icons.put(e.target,image);}catch(Exception ignored){}}icon.setImageDrawable(image!=null?image:new Symbol(e.kind==4?"book":(e.kind==1||e.kind==3)?"person":"file",primary));return row;
        }
    }
    final class Symbol extends Drawable {
        final String type;final android.graphics.Paint paint=new android.graphics.Paint(3);Symbol(String t,int color){type=t;paint.setColor(color);paint.setStyle(android.graphics.Paint.Style.STROKE);paint.setStrokeWidth(1.8f);paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);paint.setStrokeJoin(android.graphics.Paint.Join.ROUND);setBounds(0,0,dp(22),dp(22));}
        @Override public int getIntrinsicWidth(){return dp(22);}@Override public int getIntrinsicHeight(){return dp(22);}
        public void draw(android.graphics.Canvas canvas){canvas.save();canvas.translate(getBounds().left,getBounds().top);canvas.scale(getBounds().width()/24f,getBounds().height()/24f);if(type.equals("gpt")){paint.setStyle(android.graphics.Paint.Style.FILL);paint.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));paint.setTextSize(10);paint.setTextAlign(android.graphics.Paint.Align.CENTER);canvas.drawText("GPT",12,15.5f,paint);}else if(type.equals("mic")){canvas.drawRoundRect(9,3,15,15,3,3,paint);canvas.drawArc(6,7,18,19,0,180,false,paint);canvas.drawLine(12,19,12,22,paint);canvas.drawLine(9,22,15,22,paint);}else if(type.equals("book")){canvas.drawRoundRect(4,3,20,21,2,2,paint);canvas.drawLine(8,3,8,21,paint);canvas.drawLine(11,8,17,8,paint);}else if(type.equals("close")){canvas.drawLine(6,6,18,18,paint);canvas.drawLine(18,6,6,18,paint);}else if(type.equals("search")){canvas.drawCircle(10,10,6,paint);canvas.drawLine(14.5f,14.5f,21,21,paint);}else if(type.equals("web")){canvas.drawCircle(12,12,9,paint);android.graphics.Path needle=new android.graphics.Path();needle.moveTo(16.5f,7.5f);needle.lineTo(14,14);needle.lineTo(7.5f,16.5f);needle.lineTo(10,10);needle.close();canvas.drawPath(needle,paint);canvas.drawLine(10,10,14,14,paint);}else if(type.equals("play")){canvas.drawRoundRect(2,5,22,19,4,4,paint);android.graphics.Path p=new android.graphics.Path();p.moveTo(10,9);p.lineTo(16,12);p.lineTo(10,15);p.close();canvas.drawPath(p,paint);}else if(type.equals("person")){canvas.drawCircle(12,7,4,paint);canvas.drawArc(4,13,20,26,180,180,false,paint);}else {canvas.drawRoundRect(5,2,19,22,2,2,paint);canvas.drawLine(8,9,16,9,paint);canvas.drawLine(8,13,16,13,paint);canvas.drawLine(8,17,13,17,paint);}canvas.restore();}
        public void setAlpha(int a){paint.setAlpha(a);}public void setColorFilter(android.graphics.ColorFilter f){paint.setColorFilter(f);}public int getOpacity(){return android.graphics.PixelFormat.TRANSLUCENT;}
    }
}
