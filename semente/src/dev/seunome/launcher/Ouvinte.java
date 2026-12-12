package dev.seunome.launcher;

/** Só existe pra o Android deixar o launcher ler a música tocando (MediaSession pede um ouvinte de notificações). */
public class Ouvinte extends android.service.notification.NotificationListenerService {}
