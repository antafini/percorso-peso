package it.alfredo.wegovytracker;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Salva segreti (la chiave API dell'IA) cifrati con AES-GCM.
 * La chiave AES vive nell'Android Keystore: non è estraibile e non finisce
 * nei backup, quindi il valore cifrato nelle preferenze è inutile fuori da questo telefono.
 */
public final class SecureStore {
    private static final String KEYSTORE = "AndroidKeyStore";
    private static final String ALIAS = "percorso-peso-secrets";
    private static final int TAG_BITS = 128;

    private SecureStore() {}

    private static SecretKey key() throws Exception {
        KeyStore ks = KeyStore.getInstance(KEYSTORE);
        ks.load(null);
        if (ks.containsAlias(ALIAS)) return ((KeyStore.SecretKeyEntry) ks.getEntry(ALIAS, null)).getSecretKey();
        KeyGenerator kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        kg.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return kg.generateKey();
    }

    /** Salva (cifrato) il valore; stringa vuota = cancella. Rimuove l'eventuale copia in chiaro. */
    public static void put(SharedPreferences p, String name, String value) {
        SharedPreferences.Editor e = p.edit().remove(name);
        if (value == null || value.isEmpty()) {
            e.remove(name + "_enc").apply();
            return;
        }
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, key());
            byte[] iv = c.getIV();
            byte[] ct = c.doFinal(value.getBytes(StandardCharsets.UTF_8));
            String enc = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(ct, Base64.NO_WRAP);
            e.putString(name + "_enc", enc).apply();
        } catch (Exception ex) {
            // Keystore non disponibile: meglio non salvare che salvare in chiaro.
            e.remove(name + "_enc").apply();
        }
    }

    /** Legge il valore; migra automaticamente una vecchia chiave salvata in chiaro (v1.1.0). */
    public static String get(SharedPreferences p, String name) {
        String plain = p.getString(name, null);
        if (plain != null) {
            put(p, name, plain);
            return plain;
        }
        String enc = p.getString(name + "_enc", null);
        if (enc == null) return "";
        try {
            int sep = enc.indexOf(':');
            byte[] iv = Base64.decode(enc.substring(0, sep), Base64.NO_WRAP);
            byte[] ct = Base64.decode(enc.substring(sep + 1), Base64.NO_WRAP);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, key(), new GCMParameterSpec(TAG_BITS, iv));
            return new String(c.doFinal(ct), StandardCharsets.UTF_8);
        } catch (Exception ex) {
            return "";
        }
    }
}
