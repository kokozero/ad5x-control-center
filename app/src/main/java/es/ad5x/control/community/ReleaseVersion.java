// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only recognise official Community Edition release tags and their named APKs. */
final class ReleaseVersion implements Comparable<ReleaseVersion> {
    static final String CURRENT = "v0.6.0-ce.3";
    static final String PREFIX = "AD5X-Control-Center-Community-";
    private static final Pattern TAG = Pattern.compile("^v(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})(?:-ce\\.([1-9][0-9]{0,5}))?$");
    final String tag;
    private final int major, minor, patch, candidate;
    private ReleaseVersion(String tag,int major,int minor,int patch,int candidate){
        this.tag=tag;this.major=major;this.minor=minor;this.patch=patch;this.candidate=candidate;
    }
    static ReleaseVersion parse(String tag){
        if(tag==null)return null;
        Matcher m=TAG.matcher(tag);
        if(!m.matches())return null;
        return new ReleaseVersion(tag,Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),
            Integer.parseInt(m.group(3)),m.group(4)==null?Integer.MAX_VALUE:Integer.parseInt(m.group(4)));
    }
    @Override public int compareTo(ReleaseVersion other){
        int n=Integer.compare(major,other.major);if(n!=0)return n;
        n=Integer.compare(minor,other.minor);if(n!=0)return n;
        n=Integer.compare(patch,other.patch);return n!=0?n:Integer.compare(candidate,other.candidate);
    }
    static boolean newer(String tag){
        ReleaseVersion v=parse(tag);return v!=null&&v.compareTo(parse(CURRENT))>0;
    }
    static String latest(JSONArray releases){
        ReleaseVersion best=null;
        for(int i=0;i<releases.length();i++){
            JSONObject row=releases.optJSONObject(i);
            if(row==null||!Boolean.FALSE.equals(row.opt("draft")))continue;
            ReleaseVersion version=parse(row.optString("tag_name",""));
            if(version==null)continue;
            JSONArray assets=row.optJSONArray("assets");
            if(assets==null)continue;
            boolean apk=false;
            for(int j=0;j<assets.length();j++){
                JSONObject asset=assets.optJSONObject(j);
                if(asset!=null&&(PREFIX+version.tag+".apk").equals(asset.optString("name",""))
                    &&"uploaded".equals(asset.optString("state",""))&&asset.optLong("size",0)>0){apk=true;break;}
            }
            if(apk&&(best==null||version.compareTo(best)>0))best=version;
        }
        return best==null?"":best.tag;
    }
}
