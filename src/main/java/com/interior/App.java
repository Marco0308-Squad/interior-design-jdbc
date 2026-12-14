package com.interior;

import com.interior.db.DB;
import com.interior.web.ApiServer;

public class App {
    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(env("PORT", "5002"));

        System.out.println("=== Interior Design Project System (JDBC + MySQL) ===");
        DB.init();
        new ApiServer(port).start();
        System.out.println("[APP] Press Ctrl+C to stop.");
    }

    private static String env(String key, String def) {
        String v = System.getenv(key);
        return (v == null || v.isBlank()) ? def : v;
    }
}
