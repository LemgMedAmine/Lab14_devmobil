package com.example.securestoragejava.prefs;

/*
 * Auteur: Lemghili Mohammed Amine
 * Gestion securisee du token avec MasterKey et EncryptedSharedPreferences.
 */

import android.content.Context;
import android.content.SharedPreferences;

import androidx.security.crypto.EncryptedSharedPreferences;
import androidx.security.crypto.MasterKey;

public final class SecurePrefs {

    private static final String PREFS_NAME = "secure_prefs";
    private static final String KEY_API_TOKEN = "secure_api_token";
    private static final String KEY_API_TOKEN_CREATED_AT = "secure_api_token_created_at";
    private static final long TOKEN_MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L;

    private SecurePrefs() {}

    private static SharedPreferences securePrefs(Context context) throws Exception {
        MasterKey masterKey = new MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build();

        return EncryptedSharedPreferences.create(
                context,
                PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        );
    }

    public static void saveToken(Context context, String token) throws Exception {
        securePrefs(context).edit()
                .putString(KEY_API_TOKEN, token)
                .putLong(KEY_API_TOKEN_CREATED_AT, System.currentTimeMillis())
                .apply();
    }

    public static String loadToken(Context context) throws Exception {
        SharedPreferences prefs = securePrefs(context);
        if (isTokenExpired(prefs)) {
            clearToken(prefs);
            return "";
        }
        return prefs.getString(KEY_API_TOKEN, "");
    }

    public static boolean hasValidToken(Context context) throws Exception {
        SharedPreferences prefs = securePrefs(context);
        if (isTokenExpired(prefs)) {
            clearToken(prefs);
            return false;
        }
        String token = prefs.getString(KEY_API_TOKEN, "");
        return token != null && !token.isEmpty();
    }

    public static void clear(Context context) throws Exception {
        securePrefs(context).edit().clear().apply();
    }

    private static boolean isTokenExpired(SharedPreferences prefs) {
        long createdAt = prefs.getLong(KEY_API_TOKEN_CREATED_AT, 0L);
        return createdAt > 0L && System.currentTimeMillis() - createdAt > TOKEN_MAX_AGE_MS;
    }

    private static void clearToken(SharedPreferences prefs) {
        prefs.edit()
                .remove(KEY_API_TOKEN)
                .remove(KEY_API_TOKEN_CREATED_AT)
                .apply();
    }
}
