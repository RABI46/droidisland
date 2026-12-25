package com.droidisland.app.assistant;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** Key is encrypted with Android Keystore and stored outside backup. */
final class AssistantKeyStore {
    private static final String ALIAS="droidisland.assistant.gemini.v1";
    private final AtomicFile file;
    AssistantKeyStore(Context context) {
        file=new AtomicFile(new File(context.getNoBackupFilesDir(),"assistant-ai-key.bin"));
    }
    private SecretKey getKey(boolean create) throws Exception {
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        if(ks.containsAlias(ALIAS))return (SecretKey)ks.getKey(ALIAS,null);
        if(!create)return null;
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return g.generateKey();
    }
    synchronized void save(String value) throws Exception {
        if(value==null||value.trim().isEmpty()||value.length()>300)throw new IllegalArgumentException("Invalid key");
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,getKey(true));
        byte[] iv=c.getIV(), encrypted=c.doFinal(value.trim().getBytes(StandardCharsets.UTF_8));
        if(iv.length!=12)throw new IllegalStateException("Unsupported IV");
        FileOutputStream out=file.startWrite();
        try {out.write(iv);out.write(encrypted);file.finishWrite(out);}catch(Exception e){file.failWrite(out);throw e;}
    }
    synchronized String read() {
        try {
            byte[] data=file.readFully();
            if(data.length<29||data.length>500)return "";
            SecretKey k=getKey(false);if(k==null)return "";
            Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,k,new GCMParameterSpec(128,data,0,12));
            return new String(c.doFinal(data,12,data.length-12),StandardCharsets.UTF_8);
        } catch(Exception e){return "";}
    }
    synchronized void clear(){file.delete();try{KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);ks.deleteEntry(ALIAS);}catch(Exception ignored){}}
}
