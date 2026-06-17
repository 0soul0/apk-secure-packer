package src;

import java.io.*;
import java.security.MessageDigest;
import java.util.zip.Adler32;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

public class PackerMainV2 {
    public static void main(String[] args) {
        try {
            File shellDexFile = new File("temp/classes.dex");
            File payloadZipFile = new File("temp/payload.zip");
            File outputFile = new File("temp/classes_secured.dex");

            if (!shellDexFile.exists() || !payloadZipFile.exists()) {
                System.out.println("【錯誤】找不到 temp 中的 classes.dex 或 payload.zip！");
                System.exit(1);
            }

            byte[] shellDexArray = FilesToByteArray(shellDexFile);
            byte[] payloadZipArray = FilesToByteArray(payloadZipFile);

            // 核心：使用 16 碼（16 Bytes）AES 密鑰加密
            byte[] encryptedZipArray = AESEncrypt(payloadZipArray, "MySecretKey12345");

            int shellLen = shellDexArray.length;
            int encryptZipLen = encryptedZipArray.length;
            int totalLen = shellLen + encryptZipLen + 4; // 額外 4 字節紀錄 zip 長度

            byte[] newDexArray = new byte[totalLen];

            // 1. 複製外殼 DEX
            System.arraycopy(shellDexArray, 0, newDexArray, 0, shellLen);
            // 2. 複製加密後的 payload.zip
            System.arraycopy(encryptedZipArray, 0, newDexArray, shellLen, encryptZipLen);
            // 3. 追加 payload.zip 的長度在最末尾
            System.arraycopy(intToByteArray(encryptZipLen), 0, newDexArray, totalLen - 4, 4);

            // 4. 修正 DEX Header (長度、解密校驗碼)
            fixFileSizeHeader(newDexArray);
            fixSHA1Header(newDexArray);
            fixCheckSumHeader(newDexArray);

            // 輸出全新 classes.dex
            FileOutputStream fos = new FileOutputStream(outputFile);
            fos.write(newDexArray);
            fos.flush();
            fos.close();

            System.out.println("【Java核心】加固融合完成，生成 classes_secured.dex！");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private static byte[] AESEncrypt(byte[] content, String key) throws Exception {
        SecretKeySpec keySpec = new SecretKeySpec(key.getBytes("UTF-8"), "AES");
        Cipher cipher = Cipher.getInstance("AES/ECB/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE, keySpec);
        return cipher.doFinal(content);
    }

    private static byte[] FilesToByteArray(File file) throws IOException {
        long length = file.length();
        byte[] bytes = new byte[(int) length];
        FileInputStream in = new FileInputStream(file);
        in.read(bytes);
        in.close();
        return bytes;
    }

    private static byte[] intToByteArray(int value) {
        return new byte[] {
            (byte) (value & 0xFF),
            (byte) ((value >> 8) & 0xFF),
            (byte) ((value >> 16) & 0xFF),
            (byte) ((value >> 24) & 0xFF)
        };
    }

    private static void fixFileSizeHeader(byte[] dexArray) {
        byte[] newLen = intToByteArray(dexArray.length);
        System.arraycopy(newLen, 0, dexArray, 32, 4);
    }

    private static void fixSHA1Header(byte[] dexArray) throws Exception {
        MessageDigest md = MessageDigest.getInstance("SHA-1");
        md.update(dexArray, 32, dexArray.length - 32);
        byte[] newHash = md.digest();
        System.arraycopy(newHash, 0, dexArray, 12, 20);
    }

    private static void fixCheckSumHeader(byte[] dexArray) {
        Adler32 adler = new Adler32();
        adler.update(dexArray, 12, dexArray.length - 12);
        long value = adler.getValue();
        byte[] newCheckSum = intToByteArray((int) value);
        System.arraycopy(newCheckSum, 0, dexArray, 8, 4);
    }
}