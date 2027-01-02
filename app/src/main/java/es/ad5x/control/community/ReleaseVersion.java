// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Only recognise official Community Edition release tags and their named APKs. */
final class ReleaseVersion implements Comparable<ReleaseVersion> {
    static final String CURRENT = "v0.8.0-beta.1";
    static final String PREFIX = "AD5X-Control-Center-Community-";
    private static final Pattern TAG = Pattern.compile("^v(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})\\.(0|[1-9][0-9]{0,5})(?:-(ce|beta)\\.([1-9][0-9]{0,5}))?$");
    final String tag;
    private final int major, minor, patch, candidate;
    final boolean beta;
    private ReleaseVersion(String tag,int major,int minor,int patch,int candidate,boolean beta){
        this.beta=beta;
        this.tag=tag;this.major=major;this.minor=minor;this.patch=patch;this.candidate=candidate;
    }
    static ReleaseVersion parse(String tag){
        if(tag==null)return null;
        Matcher m=TAG.matcher(tag);
        if(!m.matches())return null;
        return new ReleaseVersion(tag,Integer.parseInt(m.group(1)),Integer.parseInt(m.group(2)),
            Integer.parseInt(m.group(3)),m.group(5)==null?Integer.MAX_VALUE:Integer.parseInt(m.group(5)),"beta".equals(m.group(4)));
    }
    @Override public int compareTo(ReleaseVersion other){
        int n=Integer.compare(major,other.major);if(n!=0)return n;
        n=Integer.compare(minor,other.minor);if(n!=0)return n;
        n=Integer.compare(patch,other.patch);if(n!=0)return n;
        if(beta!=other.beta)return beta?-1:1; // every beta comes before the release it prepares
        return Integer.compare(candidate,other.candidate);
    }
    static boolean newer(String tag){
        ReleaseVersion v=parse(tag);return v!=null&&v.compareTo(parse(CURRENT))>0;
    }
    /** {SHA-256, size} that GitHub publishes for the APK of that release, or null. */
    static String[] file(JSONArray releases,String tag){
        for(int i=0;i<releases.length();i++){
            JSONObject row=releases.optJSONObject(i);
            if(row==null||!tag.equals(row.optString("tag_name",""))||!Boolean.FALSE.equals(row.opt("draft")))continue;
            JSONArray assets=row.optJSONArray("assets");
            for(int j=0;assets!=null&&j<assets.length();j++){
                JSONObject asset=assets.optJSONObject(j);
                if(asset==null||!(PREFIX+tag+".apk").equals(asset.optString("name","")))continue;
                String digest=asset.optString("digest","");long size=asset.optLong("size",0);
                return digest.matches("sha256:[0-9a-f]{64}")&&size>0?new String[]{digest.substring(7),String.valueOf(size)}:null;
            }
        }
        return null;
    }
    /** Betas are only offered to devices that already run one. */
    static String latest(JSONArray releases){return latest(releases,parse(CURRENT).beta);}
    static String latest(JSONArray releases,boolean betas){
        ReleaseVersion best=null;
        for(int i=0;i<releases.length();i++){
            JSONObject row=releases.optJSONObject(i);
            if(row==null||!Boolean.FALSE.equals(row.opt("draft")))continue;
            ReleaseVersion version=parse(row.optString("tag_name",""));
            if(version==null||(version.beta&&!betas))continue;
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
