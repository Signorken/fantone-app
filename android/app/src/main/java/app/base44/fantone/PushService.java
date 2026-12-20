package app.base44.fantone;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import java.util.Map;

// Riceve le notifiche push (messaggi solo-dati) e le mostra; il tocco apre la pagina indicata.
public class PushService extends FirebaseMessagingService {
    private static final String CHANNEL = "fantone";

    @Override
    public void onMessageReceived(@NonNull RemoteMessage m) {
        if (!getSharedPreferences(MainActivity.PREFS, MODE_PRIVATE).getBoolean("push_on", false)) return;
        Map<String, String> d = m.getData();
        String title = d.get("title"), body = d.get("body"), url = d.get("url"), tag = d.get("tag");
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(new NotificationChannel(CHANNEL, "FantOne", NotificationManager.IMPORTANCE_HIGH));
        Intent open = new Intent(this, MainActivity.class).putExtra("url", url == null ? "/" : url)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int id = (int) (System.currentTimeMillis() & 0x7fffffff);
        PendingIntent pi = PendingIntent.getActivity(this, id, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        NotificationCompat.Builder n = new NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat).setColor(0xFFFFC30A)
            .setContentTitle(title == null ? "FantOne" : title).setContentText(body)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true).setContentIntent(pi).setPriority(NotificationCompat.PRIORITY_HIGH);
        try { nm.notify(tag, tag == null ? id : 1, n.build()); } catch (SecurityException ignored) { }
    }
}
