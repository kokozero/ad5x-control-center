// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import android.content.Context;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.LinkProperties;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.RouteInfo;
import android.os.Build;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.Proxy;
import java.net.URL;

/**
 * "VPN only" mode for a phone used away from home. The printer API is plain HTTP, and on a foreign Wi-Fi another
 * device may own the printer's private address, so nothing is sent unless a VPN has a route to that address.
 */
final class VpnRoute {
    static final String BLOCKED="Solo por VPN: la VPN está apagada o no llega a la impresora. No se ha enviado ningún dato.";
    static final String PAUSE_ONLY="Solo por VPN: desde este dispositivo solo se puede pausar. Reanuda o cancela desde casa.";
    static final class Blocked extends IOException {
        private static final long serialVersionUID=1L;
        Blocked(){super(BLOCKED);}
    }
    private static volatile ConnectivityManager networks;
    private static volatile SharedPreferences prefs;
    static void init(Context c){
        networks=c.getApplicationContext().getSystemService(ConnectivityManager.class);
        prefs=c.getApplicationContext().getSharedPreferences("local_printer",Context.MODE_PRIVATE);
    }
    static boolean only(){SharedPreferences p=prefs;return p!=null&&p.getBoolean("vpnOnly",false);}
    static boolean reachable(String ip){
        if(!only())return true;
        try{return find(ip)!=null;}catch(Exception e){return false;}
    }
    static HttpURLConnection open(URL url)throws IOException{
        if(!only())return (HttpURLConnection)url.openConnection(Proxy.NO_PROXY);
        Network vpn=find(url.getHost());
        if(vpn==null)throw new Blocked();
        // Bound to the VPN: if it drops now, the request fails instead of leaving through Wi-Fi.
        return (HttpURLConnection)vpn.openConnection(url,Proxy.NO_PROXY);
    }
    private static Network find(String ip)throws IOException{
        ConnectivityManager cm=networks;if(cm==null)return null;
        InetAddress target=InetAddress.getByName(ip); // callers only pass numeric private addresses
        for(Network n:cm.getAllNetworks()){
            NetworkCapabilities c=cm.getNetworkCapabilities(n);LinkProperties p=cm.getLinkProperties(n);
            if(c==null||p==null||!c.hasTransport(NetworkCapabilities.TRANSPORT_VPN))continue;
            RouteInfo best=null;
            for(RouteInfo r:p.getRoutes())
                if(r.matches(target)&&(best==null||r.getDestination().getPrefixLength()>best.getDestination().getPrefixLength()))best=r;
            // A catch-all route is what commercial VPNs offer; it does not show that this one leads home.
            if(best==null||best.getDestination().getPrefixLength()<8)continue;
            if(Build.VERSION.SDK_INT>=33&&best.getType()!=RouteInfo.RTN_UNICAST)continue;
            return n;
        }
        return null;
    }
}
