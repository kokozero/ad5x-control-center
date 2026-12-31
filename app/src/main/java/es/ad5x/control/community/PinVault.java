// SPDX-License-Identifier: GPL-3.0-only
package es.ad5x.control.community;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Base64;
import java.util.concurrent.ConcurrentHashMap;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Encrypts printer PINs at rest with a key that never leaves the Android Keystore. */
final class PinVault {
    interface Box { String seal(String plain)throws Exception; String open(String sealed)throws Exception; }
    static Box box=new Keystore(); // replaced by the JVM tests, which have no Android Keystore
    // Profiles are re-read on every poll; avoid a Keystore round trip each time.
    private static final ConcurrentHashMap<String,String> opened=new ConcurrentHashMap<>();

    /** Null when the PIN cannot be encrypted and read back. */
    static String seal(String pin){
        try{String sealed=box.seal(pin);return pin.equals(box.open(sealed))?sealed:null;}
        catch(Exception ex){return null;}
    }
    /** Empty when the key or the stored text is no longer usable: the user has to enter the PIN again. */
    static String open(String sealed){
        String pin=opened.get(sealed);
        if(pin!=null)return pin;
        try{pin=box.open(sealed);opened.put(sealed,pin);return pin;}
        catch(Exception ex){return "";}
    }
    private static final class Keystore implements Box {
        private static final String ALIAS="nexo_pin_v1",MODE="AES/GCM/NoPadding";
        private static SecretKey key(boolean create)throws Exception{
            KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
            SecretKey key=(SecretKey)store.getKey(ALIAS,null);
            if(key!=null)return key;
            if(!create)throw new java.security.KeyStoreException();
            KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
            gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
            return gen.generateKey();
        }
        @Override public String seal(String plain)throws Exception{
            Cipher c=Cipher.getInstance(MODE);c.init(Cipher.ENCRYPT_MODE,key(true));
            Base64.Encoder e=Base64.getEncoder();
            return e.encodeToString(c.getIV())+":"+e.encodeToString(c.doFinal(plain.getBytes(StandardCharsets.UTF_8)));
        }
        @Override public String open(String sealed)throws Exception{
            String[] p=sealed.split(":",2);
            Cipher c=Cipher.getInstance(MODE);
            c.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,Base64.getDecoder().decode(p[0])));
            return new String(c.doFinal(Base64.getDecoder().decode(p[1])),StandardCharsets.UTF_8);
        }
    }
}
