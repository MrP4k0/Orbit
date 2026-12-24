package pl.paklo.orbit;

import android.os.*;
import android.text.Html;
import java.io.*;
import java.util.*;
import java.util.regex.*;
import javax.net.ssl.HttpsURLConnection;
import java.net.URL;

final class Credits {
    static final Pattern ID=Pattern.compile("^(?:spotify:track:|https://open[.]spotify[.]com/track/)?([a-zA-Z0-9]{22})(?:[?][^#]*)?$");
    static final Pattern TAG=Pattern.compile("<meta\\s+[^>]*>",Pattern.CASE_INSENSITIVE);
    static final Pattern CONTENT=Pattern.compile("content\\s*=\\s*\"([^\"]*)\"",Pattern.CASE_INSENSITIVE);
    static String id(String source){
        Matcher m=ID.matcher(source);return m.matches()?m.group(1):"";
    }
    static void collect(LinkedHashSet<String> names,Object field){
        if(names.size()>=24)return;
        if(field instanceof CharSequence){
            String name=NowPlaying.clean(field.toString());
            if(!name.isEmpty())names.add(name);
        }else if(field instanceof String[]){
            for(String s:(String[])field){if(names.size()>=24)break;collect(names,s);}
        }else if(field instanceof List<?>){
            for(Object s:(List<?>)field){if(names.size()>=24)break;if(s instanceof CharSequence)collect(names,s);}
        }
    }
    static String local(Bundle b){
        LinkedHashSet<String> full=new LinkedHashSet<>(),primary=new LinkedHashSet<>();
        collect(full,b.get("artists"));collect(primary,b.get("artist"));
        String lead=String.join(", ",primary),many=String.join(", ",full);
        if(many.isEmpty())return lead;
        if(lead.isEmpty()||many.contains(lead))return many;
        if(lead.contains(many))return lead;
        primary.addAll(full);return String.join(", ",primary);
    }
    static String parse(String html){
        Matcher tags=TAG.matcher(html);
        String fallback="";
        while(tags.find()){
            String tag=tags.group();
            Matcher val=CONTENT.matcher(tag);
            if(!val.find())continue;
            if(tag.contains("\"music:musician_description\""))
                return NowPlaying.clean(Html.fromHtml(val.group(1),Html.FROM_HTML_MODE_LEGACY).toString());
            if(tag.contains("\"og:description\"")){
                String s=Html.fromHtml(val.group(1),Html.FROM_HTML_MODE_LEGACY).toString();
                if(s.contains(" · "))fallback=NowPlaying.clean(s.substring(0,s.indexOf(" · ")));
            }
        }
        return fallback;
    }
    static String fetch(String key){
        if(!key.matches("[a-zA-Z0-9]{22}"))return "";
        HttpsURLConnection http=null;
        try{
            http=(HttpsURLConnection)new URL("https://open.spotify.com/track/"+key).openConnection();
            http.setInstanceFollowRedirects(false);http.setUseCaches(false);
            http.setReadTimeout(4500);http.setConnectTimeout(4500);
            http.setRequestProperty("Accept","text/html");
            if(http.getResponseCode()!=200)return "";
            try(Reader in=new InputStreamReader(http.getInputStream(),"UTF-8")){
                char[] buf=new char[4096];StringBuilder page=new StringBuilder();int n;
                while(page.length()<65536&&(n=in.read(buf))>0){
                    page.append(buf,0,n);
                    if(page.indexOf("</head>")>=0||page.indexOf("music:musician_description")>=0&&page.indexOf(">",page.indexOf("music:musician_description"))>=0)break;
                }
                return parse(page.toString());
            }
        }catch(IOException|RuntimeException e){return "";}
        finally{if(http!=null)http.disconnect();}
    }
}
