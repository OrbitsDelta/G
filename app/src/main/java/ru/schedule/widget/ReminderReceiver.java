package ru.schedule.widget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class ReminderReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        String a = intent == null ? null : intent.getAction();
        if (a == null) return;
        /* при смене часов/перезагрузке тоже проверяем: то, что подошло, покажем, остальное перепланируем */
        Reminders.fire(ctx);
    }
}
