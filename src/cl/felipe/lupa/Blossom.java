package cl.felipe.lupa;

import android.content.*;
import android.net.Uri;
import java.util.*;
import java.io.*;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;
import org.json.*;
import cl.felipe.lupa.MainActivity.Entry;

final class Blossom {
    static final String SITE="https://mangas-chi.vercel.app";
    static final String APP="org.chromium.webapk.aa958bb09c922db3f_v2";
    final List<Entry> titles=new ArrayList<>();
    final Map<String,Entry> aliases=new HashMap<>(), ids=new HashMap<>();
    static String read(InputStream stream) throws IOException {
        try(Reader input=new InputStreamReader(stream,"UTF-8")){
            StringBuilder data=new StringBuilder();
            char[] buf=new char[4096];
            int n;
            while((n=input.read(buf))!=-1){
                if(data.length()+n>1000000)throw new IOException();
                data.append(buf,0,n);
            }
            return data.toString();
        }
    }
    Blossom(Context ctx){
        try{
            JSONArray catalog=new JSONArray(read(ctx.getResources().openRawResource(R.raw.mangas)));
            for(int i=0;i<catalog.length();i++){
                JSONObject m=catalog.getJSONObject(i);
                Set<String> names=new LinkedHashSet<>();
                names.add(m.getString("title"));
                names.add(m.optString("japanese",""));
                names.add(m.getString("id").replace('-',' '));
                JSONArray alt=m.getJSONArray("alternativeNames");
                for(int j=0;j<alt.length();j++)names.add(alt.getString(j));
                Entry e=new Entry(4,m.getString("title"),String.join(" ",names),m.getString("id"),null);
                titles.add(e);
                ids.put("anilist-"+m.getLong("aniListId"),e);
                for(String name:names){
                    String key=MainActivity.normalize(name);
                    if(!key.isEmpty()&&aliases.get(key)!=e)aliases.put(key,aliases.containsKey(key)?null:e);
                }
            }
        }catch(Exception error){android.util.Log.w("Lupa","Catálogo local no disponible");}
    }
    void open(MainActivity activity,Entry e){
        Uri url=Uri.parse(SITE+"/leer/").buildUpon().appendPath(e.target).build();
        Intent intent=new Intent(Intent.ACTION_VIEW,url).setPackage(APP);
        try{activity.startActivity(intent);activity.finish();}
        catch(ActivityNotFoundException missing){
            try{activity.startActivity(intent.setPackage(null));activity.finish();}
            catch(ActivityNotFoundException ex){activity.message("Instala un navegador para abrir Manga Blossom.");}
        }
    }
    List<Entry> find(String query) throws Exception {
        Uri uri=Uri.parse(SITE+"/api/manga-search").buildUpon().appendQueryParameter("q",query).build();
        HttpsURLConnection conn=(HttpsURLConnection)new URL(uri.toString()).openConnection();
        conn.setConnectTimeout(6000);
        conn.setReadTimeout(10000);
        conn.setInstanceFollowRedirects(false);
        try{
            if(conn.getResponseCode()!=200)throw new IOException();
            JSONObject response=new JSONObject(read(conn.getInputStream()));
            if(response.has("error"))throw new IOException();
            JSONArray items=response.getJSONArray("items");
            Map<String,Entry> results=new LinkedHashMap<>();
            for(int i=0;i<items.length();i++){
                JSONObject m=items.getJSONObject(i).getJSONObject("manga");
                String id=m.optString("id"),title=m.optString("title").trim();
                if(!Boolean.FALSE.equals(m.opt("isAdult"))||!id.matches("anilist-[1-9][0-9]{0,9}")||title.isEmpty())continue;
                results.put(id,ids.containsKey(id)?ids.get(id):new Entry(4,title,"Manga Blossom",id,null));
            }
            return new ArrayList<>(results.values());
        }finally{conn.disconnect();}
    }
}
