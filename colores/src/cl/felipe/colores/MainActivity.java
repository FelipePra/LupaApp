package cl.felipe.colores;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.util.*;

public class MainActivity extends Activity {
    private static final int PICK=1,CAMERA=2;
    private final ArrayList<Integer> palette=new ArrayList<>();
    private LinearLayout body,swatches;
    private TextView value;
    private ColorImage picture;
    private Uri pending;
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+.5f);}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        if(saved!=null&&saved.getString("pending")!=null)pending=Uri.parse(saved.getString("pending"));
        if(saved!=null){int[] colors=saved.getIntArray("colors");if(colors!=null)for(int c:colors)palette.add(c);}
        getWindow().setStatusBarColor(Color.rgb(19,23,21));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        body=new LinearLayout(this);body.setOrientation(1);body.setPadding(dp(20),dp(16),dp(20),dp(24));body.setBackgroundColor(0xff131715);scroll.addView(body);setContentView(scroll);
        scroll.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;});scroll.requestApplyInsets();
        TextView title=new TextView(this);title.setText("Paleta");title.setTextColor(Color.WHITE);title.setTextSize(30);title.setTypeface(null,1);body.addView(title);
        TextView intro=new TextView(this);intro.setText("Elige una imagen y toca sus colores.");intro.setTextColor(0xffc3d0c6);intro.setTextSize(15);intro.setPadding(0,dp(8),0,dp(16));body.addView(intro);
        LinearLayout actions=new LinearLayout(this);body.addView(actions);
        Button camera=new Button(this);camera.setText("Cámara");camera.setOnClickListener(v->camera());actions.addView(camera,new LinearLayout.LayoutParams(0,dp(54),1));
        Button gallery=new Button(this);gallery.setText("Elegir foto");gallery.setOnClickListener(v->choose());actions.addView(gallery,new LinearLayout.LayoutParams(0,dp(54),1));
        picture=new ColorImage();body.addView(picture,new LinearLayout.LayoutParams(-1,dp(310)));
        value=new TextView(this);value.setTextColor(Color.WHITE);value.setTextSize(18);value.setPadding(0,dp(16),0,dp(8));body.addView(value);
        swatches=new LinearLayout(this);body.addView(swatches);
        Button save=new Button(this);save.setText("Guardar paleta");save.setOnClickListener(v->save());body.addView(save);
        Button show=new Button(this);show.setText("Paletas guardadas");show.setOnClickListener(v->showSaved());body.addView(show);
        Button clear=new Button(this);clear.setText("Limpiar selección");clear.setOnClickListener(v->{palette.clear();render();});body.addView(clear);
        render();
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);if(pending!=null)state.putString("pending",pending.toString());int[] c=new int[palette.size()];for(int i=0;i<c.length;i++)c[i]=palette.get(i);state.putIntArray("colors",c);}
    private void choose(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);try{startActivityForResult(i,PICK);}catch(ActivityNotFoundException e){notice("No hay selector de imágenes disponible.");}}
    private void camera(){
        ContentValues data=new ContentValues();data.put(MediaStore.Images.Media.DISPLAY_NAME,"Paleta-temporal-"+System.currentTimeMillis()+".jpg");data.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");data.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/Paleta");data.put(MediaStore.Images.Media.IS_PENDING,1);
        try{pending=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,data);if(pending==null)throw new IOException();Intent i=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);i.putExtra(MediaStore.EXTRA_OUTPUT,pending);i.setClipData(ClipData.newRawUri("foto",pending));i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivityForResult(i,CAMERA);}catch(Exception e){deletePending();notice("No se pudo abrir la cámara.");}
    }
    private void deletePending(){if(pending!=null){try{getContentResolver().delete(pending,null,null);}catch(Exception ignored){}pending=null;}}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);
        Uri uri=request==CAMERA?pending:data==null?null:data.getData();
        if(result==RESULT_OK&&uri!=null)load(uri,request==CAMERA);
        else if(request==CAMERA)deletePending();
    }
    private void load(Uri uri,boolean temporary){new Thread(()->{Bitmap bitmap=null;try{
        BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,opts);}
        int max=Math.max(opts.outWidth,opts.outHeight);opts.inSampleSize=1;while(max/opts.inSampleSize>2048)opts.inSampleSize*=2;opts.inJustDecodeBounds=false;
        try(InputStream in=getContentResolver().openInputStream(uri)){bitmap=BitmapFactory.decodeStream(in,null,opts);}
        int orientation=1;try(InputStream in=getContentResolver().openInputStream(uri)){if(in!=null)orientation=new android.media.ExifInterface(in).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION,1);}catch(Exception ignored){}
        if(bitmap!=null&&orientation!=1){Matrix transform=new Matrix();switch(orientation){
            case 2:transform.setScale(-1,1);break;case 3:transform.setRotate(180);break;case 4:transform.setScale(1,-1);break;
            case 5:transform.setRotate(90);transform.postScale(-1,1);break;case 6:transform.setRotate(90);break;
            case 7:transform.setRotate(-90);transform.postScale(-1,1);break;case 8:transform.setRotate(-90);break;default:break;}
            bitmap=Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),transform,true);
        }
        }catch(Exception ignored){}
        final Bitmap loaded=bitmap;runOnUiThread(()->{if(temporary)deletePending();if(loaded==null)notice("No se pudo leer la imagen.");else picture.setBitmap(loaded);});
        }).start();}
    private void render(){swatches.removeAllViews();value.setText(palette.isEmpty()?"Toca un color en la imagen":"Último color · "+hex(palette.get(palette.size()-1)));for(int c:palette){TextView swatch=new TextView(this);swatch.setText(hex(c));swatch.setTextSize(9);swatch.setGravity(Gravity.CENTER);swatch.setTextColor(Color.luminance(c)>.4?Color.BLACK:Color.WHITE);swatch.setBackgroundColor(c);swatch.setOnClickListener(v->{((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Color",hex(c)));Toast.makeText(this,"Color copiado",Toast.LENGTH_SHORT).show();});swatches.addView(swatch,new LinearLayout.LayoutParams(0,dp(68),1));}}
    private String hex(int c){return String.format(Locale.ROOT,"#%06X",c&0xffffff);}
    private void notice(String text){new AlertDialog.Builder(this).setMessage(text).setPositiveButton("Entendido",null).show();}
    private void save(){if(palette.isEmpty()){notice("Elige al menos un color.");return;}EditText name=new EditText(this);name.setHint("Nombre de la paleta");new AlertDialog.Builder(this).setTitle("Guardar paleta").setView(name).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,w)->{String n=name.getText().toString().trim();if(n.isEmpty()){notice("Escribe un nombre para guardar la paleta.");return;}try{JSONArray all=new JSONArray(getPreferences(0).getString("palettes","[]"));JSONArray colors=new JSONArray();for(int c:palette)colors.put(c);all.put(new JSONObject().put("name",n).put("colors",colors));if(!getPreferences(0).edit().putString("palettes",all.toString()).commit())throw new IOException();Toast.makeText(this,"Paleta guardada",Toast.LENGTH_SHORT).show();}catch(Exception e){notice("No se pudo guardar la paleta.");}}).show();}
    private void showSaved(){try{JSONArray all=new JSONArray(getPreferences(0).getString("palettes","[]"));if(all.length()==0){notice("Aún no tienes paletas guardadas.");return;}String[] names=new String[all.length()];for(int i=0;i<names.length;i++)names[i]=all.getJSONObject(i).getString("name");new AlertDialog.Builder(this).setTitle("Paletas guardadas").setItems(names,(d,index)->{try{JSONObject item=all.getJSONObject(index);new AlertDialog.Builder(this).setTitle(item.getString("name")).setItems(new String[]{"Abrir","Eliminar"},(d2,choice)->{try{if(choice==0){JSONArray colors=item.getJSONArray("colors");palette.clear();for(int k=0;k<colors.length();k++)palette.add(colors.getInt(k));render();}else new AlertDialog.Builder(this).setMessage("¿Eliminar esta paleta?").setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(dd,ww)->{all.remove(index);getPreferences(0).edit().putString("palettes",all.toString()).apply();}).show();}catch(Exception e){notice("No se pudo abrir la paleta.");}}).show();}catch(Exception e){notice("No se pudo abrir la paleta.");}}).setNegativeButton("Cerrar",null).show();}catch(Exception e){notice("No se pudieron leer las paletas.");}}
    final class ColorImage extends View{
        Bitmap bitmap;Matrix matrix=new Matrix();Matrix inverse=new Matrix();Paint paint=new Paint(3);
        ColorImage(){super(MainActivity.this);setBackgroundColor(0xff29342c);setContentDescription("Imagen para seleccionar colores");}
        void setBitmap(Bitmap b){bitmap=b;invalidate();}
        @Override protected void onDraw(Canvas c){super.onDraw(c);if(bitmap==null){paint.setColor(0xffc3d0c6);paint.setTextSize(dp(15));c.drawText("Selecciona una imagen",dp(20),getHeight()/2,paint);return;}float scale=Math.min((float)getWidth()/bitmap.getWidth(),(float)getHeight()/bitmap.getHeight());matrix.reset();matrix.postScale(scale,scale);matrix.postTranslate((getWidth()-bitmap.getWidth()*scale)/2,(getHeight()-bitmap.getHeight()*scale)/2);c.drawBitmap(bitmap,matrix,paint);}
        @Override public boolean onTouchEvent(android.view.MotionEvent e){if(e.getAction()!=MotionEvent.ACTION_UP||bitmap==null)return true;if(!matrix.invert(inverse))return true;float[] p={e.getX(),e.getY()};inverse.mapPoints(p);int x=(int)p[0],y=(int)p[1];if(x<0||y<0||x>=bitmap.getWidth()||y>=bitmap.getHeight())return true;if(palette.size()>=8){notice("La paleta admite hasta 8 colores.");return true;}palette.add(bitmap.getPixel(x,y)|0xff000000);render();performClick();return true;}
        @Override public boolean performClick(){super.performClick();return true;}
    }
}
