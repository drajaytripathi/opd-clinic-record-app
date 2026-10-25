package com.vinyasvastha.opdrecord;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

final class DeviceKey {

    private DeviceKey() { }

    static String hash(String androidId) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(androidId.getBytes("UTF-8"));
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException | java.io.UnsupportedEncodingException impossible) {
            throw new RuntimeException(impossible);
        }
    }
}
