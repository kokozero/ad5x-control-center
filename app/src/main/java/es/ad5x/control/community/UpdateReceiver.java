// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInstaller;

/** Result of an installation, and the first moment of a new version. Not exported. */
public final class UpdateReceiver extends BroadcastReceiver {
    static final String RESULT="es.ad5x.control.community.UPDATE_RESULT";
    @Override public void onReceive(Context c,Intent intent){
        if(Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())){
            SharedPreferences prefs=c.getSharedPreferences("local_printer",Context.MODE_PRIVATE);
            if(!prefs.getBoolean("monitorEnabled",true)||PrinterProfiles.list(prefs).isEmpty())return;
            // Updating closes the app: go on monitoring, and say so because Android does not let it reopen the panel.
            try{c.startForegroundService(new Intent(c,MonitorService.class).setAction(MonitorService.ACTION_UPDATED));}
            catch(RuntimeException e){android.util.Log.w("Nexo","restart after update",e);}
            return;
        }
        if(!RESULT.equals(intent.getAction()))return;
        int status=intent.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
        if(status==PackageInstaller.STATUS_PENDING_USER_ACTION){
            Intent ask=intent.getParcelableExtra(Intent.EXTRA_INTENT);
            UpdateInstaller.confirmation=ask;UpdateInstaller.state=UpdateInstaller.State.CONFIRM;
            if(ask!=null&&MonitorService.panelVisible)try{c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));}catch(RuntimeException ignored){}
            return;
        }
        UpdateInstaller.confirmation=null;
        UpdateInstaller.state=status==PackageInstaller.STATUS_SUCCESS||status==PackageInstaller.STATUS_FAILURE_ABORTED?UpdateInstaller.State.IDLE:UpdateInstaller.State.FAILED;
        if(UpdateInstaller.state==UpdateInstaller.State.FAILED)android.util.Log.w("Nexo","install status "+status+" "+intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE));
    }
}
