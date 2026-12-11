package org.ganimede.fixture;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Person;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.net.Uri;

import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * A chat notification with two voice notes, the way chat apps post them: one MessagingStyle notification whose
 * messages carry audio from this app's own provider. `am broadcast -n org.ganimede.fixture/.Post [--ez secret true]`.
 * `--es shape a|b|c|d|e|f|h --ei upto k` posts the first k messages of a chat with text before the notes, the way Telegram
 * re-posts the conversation with one message more on each arrival (issue 083): (a) "Ciao", a text with a link, note A,
 * note B; (b) "Ciao", A, B; (c) "Ciao", a bare link, A, B; (d) a text with a link, A; (e) as (a), the app revoking the
 * read grant of its earlier notes before each re-post; (f) as (a), the link message carrying a preview image as its data;
 * (h) one note whose stream never ends (Notes "hang.wav"); (s) a note sent slowly (Notes "slow.wav"), then note A;
 * (x) one note whose provider takes 20 s to fail its open (Notes "block.wav");
 * (g) a reliable pipe held open until source death; (p) the same ordinary pipe; (t) typed-only audio.
 * (m) a group chat (conversation title, a different sender per message): a text, note A, a text (issue 083, Telegram groups);
 * (n) as (m), the app revoking the read grant of its earlier notes before each re-post; (l) a group chat of 40 texts, longer
 * than the opened message shows at once (issue 268); (u) a chat of two in texts, Anna's and, third of five, one of the
 * user's own (a null sender, issue 268); (mail) a mail as mail apps post it, no chat: BigTextStyle, the sender as title,
 * the subject as text and again on bigText's first line, then a body longer than the opened message shows at once (issue 271).
 * `--es mime audio/ogg` sets the notes' type.
 * --ez refuseFirst true refuses arrival; --ez die true kills the source without cancelling its notifications.
 * --ei from k omits the first k messages, as a chat discarding older messages does.
 * `--ei id n` posts under another id (default 1); `--ez cancel true` cancels that id instead of posting.
 * `--ez duck true` only takes audio focus (GAIN_TRANSIENT_MAY_DUCK) and releases it at once, as a notification sound does.
 * `--ez inapp true` posts on a low-importance channel, as Telegram does while it is open on another chat; `--ez nouri true`
 * posts the notes without their audio, as Telegram does before the file is downloaded (issue 083).
 * `--ez quiet true` updates a shown notification without sounding again (setOnlyAlertOnce), as a chat app does.
 * The notes are silent WAVs of 30 and 40 s: their sizes tell which one plays, and they last long enough to be checked
 * while playing.
 */
public final class Post extends BroadcastReceiver {
    /** Registered listeners may post over Android's 50-notification quota: exercise a real 99+ badge. */
    public static final class BadgeListener extends android.service.notification.NotificationListenerService {}

    @Override public void onReceive(Context c, Intent i) {
        // SIGKILL leaves the posted notification in Android, unlike force-stop which cancels it and sweeps the copy.
        if (i.getBooleanExtra("die", false)) { android.os.Process.killProcess(android.os.Process.myPid()); return; }
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (i.getBooleanExtra("cancelAll", false)) { nm.cancelAll(); return; }
        int id = i.getIntExtra("id", 1);
        if (i.getBooleanExtra("cancel", false)) { nm.cancel(id); return; }
        if (i.getBooleanExtra("duck", false)) { // what a sounding notification asks for; the loss is notified on the request
            AudioManager am = c.getSystemService(AudioManager.class);
            AudioFocusRequest r = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION).build()).build();
            am.requestAudioFocus(r); am.abandonAudioFocusRequest(r);
            return;
        }
        nm.createNotificationChannel(new NotificationChannel("chat", "Chat", NotificationManager.IMPORTANCE_DEFAULT));
        boolean inapp = i.getBooleanExtra("inapp", false), nouri = i.getBooleanExtra("nouri", false);
        if (inapp) nm.createNotificationChannel(new NotificationChannel("inapp", "In app", NotificationManager.IMPORTANCE_LOW));
        if ("mail".equals(i.getStringExtra("shape"))) {
            nm.createNotificationChannel(new NotificationChannel("mail", "Posta", NotificationManager.IMPORTANCE_DEFAULT));
            String subject = "Le letture sono arrivate", body = "Ciao, abbiamo scelto i libri di gennaio.\n" + java.util.stream.IntStream
                    .rangeClosed(1, 12).mapToObj(k -> k + ". Capitoli da leggere per l'incontro numero " + k
                            + ": portate le vostre note, ne parliamo insieme con calma e poi scegliamo il libro seguente.")
                    .collect(java.util.stream.Collectors.joining("\n")) + "\nA presto, Marta";
            nm.notify(id, new Notification.Builder(c, "mail").setSmallIcon(android.R.drawable.ic_dialog_email)
                    .setContentTitle("Marta Bianchi").setContentText(subject)
                    .setStyle(new Notification.BigTextStyle().bigText(subject + "\n" + body))
                    .setOnlyAlertOnce(i.getBooleanExtra("quiet", false)).setCategory(Notification.CATEGORY_EMAIL).build());
            return;
        }
        Person anna = new Person.Builder().setName("Anna").build();
        Notification.MessagingStyle style = new Notification.MessagingStyle(new Person.Builder().setName("Me").build());
        long now = System.currentTimeMillis();
        String shape = i.getStringExtra("shape"), link = "Offerta https://example.com/a";
        if ("g".equals(shape) || "p".equals(shape) || "t".equals(shape))
            Notes.prepareNote(i.getBooleanExtra("refuseFirst", false), "p".equals(shape));
        String[] chat = shape == null ? new String[]{"30", "40"} : switch (shape) {
            case "b" -> new String[]{"Ciao", "30", "40"};
            case "c" -> new String[]{"Ciao", "https://example.com/a", "30", "40"};
            case "d" -> new String[]{link, "30"};
            case "m", "n" -> new String[]{"Ciao", "30", "Dopo"};
            case "l" -> java.util.stream.IntStream.rangeClosed(1, 40).mapToObj(k -> "Messaggio " + k).toArray(String[]::new);
            case "u" -> new String[]{"Ci vediamo stasera?", "Porto io il vino", "Perfetto, io il dolce", "Alle otto?", "Ti aspetto"};
            case "h" -> new String[]{"hang"};
            case "s" -> new String[]{"slow", "30"};
            case "x" -> new String[]{"block"};
            case "g", "p" -> new String[]{"gated"};
            case "t" -> new String[]{"typed"};
            default -> new String[]{"Ciao", link, "30", "40"};
        };
        boolean group = "m".equals(shape) || "n".equals(shape) || "l".equals(shape);
        if (group) style.setConversationTitle("Gruppo").setGroupConversation(true);
        String[] senders = {"Alfa", "Beta", "Gamma"};
        int upto = Math.min(chat.length, i.getIntExtra("upto", chat.length));
        for (int k = Math.max(0, i.getIntExtra("from", 0)); k < upto; k++) {
            boolean note = chat[k].matches("\\d+|hang|slow|block|gated|typed");
            Notification.MessagingStyle.Message m = new Notification.MessagingStyle.Message(
                    note ? "Nota " + chat[k] : chat[k], now + k,
                    group ? new Person.Builder().setName(senders[k % senders.length]).build() : "u".equals(shape) && k == 2 ? null : anna);
            if (note && !nouri) {
                Uri uri = Uri.parse("content://org.ganimede.fixture.notes/"
                        + (chat[k].matches("\\d+") ? wav(c, Integer.parseInt(chat[k])).getName() : chat[k] + ".wav"));
                if (chat[k].equals("typed") || "p".equals(shape)) wav(c, 30);
                if (chat[k].equals("slow") || chat[k].equals("gated")) wav(c, 1); // what Notes streams
                if (("e".equals(shape) || "n".equals(shape)) && k < upto - 1) c.revokeUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                m.setData(i.getStringExtra("mime") == null ? "audio/wav" : i.getStringExtra("mime"), uri);
            } else if ("f".equals(shape) && chat[k].equals(link)) {
                m.setData("image/png", Uri.parse("content://org.ganimede.fixture.notes/preview.png"));
            }
            style.addMessage(m);
        }
        nm.notify(id, new Notification.Builder(c, inapp ? "inapp" : "chat").setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setStyle(style).setOnlyAlertOnce(i.getBooleanExtra("quiet", false)).setCategory(Notification.CATEGORY_MESSAGE)
                .setVisibility(i.getBooleanExtra("secret", false) ? Notification.VISIBILITY_SECRET : Notification.VISIBILITY_PRIVATE)
                .build());
    }

    /** s seconds of silence: 8 kHz, 16-bit mono PCM. */
    private static File wav(Context c, int s) {
        File f = new File(c.getFilesDir(), s + ".wav");
        int data = 8000 * 2 * s;
        try (DataOutputStream o = new DataOutputStream(new FileOutputStream(f))) {
            o.writeBytes("RIFF"); o.writeInt(Integer.reverseBytes(36 + data)); o.writeBytes("WAVEfmt ");
            o.writeInt(Integer.reverseBytes(16)); o.writeShort(Short.reverseBytes((short) 1)); o.writeShort(Short.reverseBytes((short) 1));
            o.writeInt(Integer.reverseBytes(8000)); o.writeInt(Integer.reverseBytes(16000));
            o.writeShort(Short.reverseBytes((short) 2)); o.writeShort(Short.reverseBytes((short) 16));
            o.writeBytes("data"); o.writeInt(Integer.reverseBytes(data)); o.write(new byte[data]);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return f;
    }
}
