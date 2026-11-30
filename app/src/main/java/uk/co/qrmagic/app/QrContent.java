package uk.co.qrmagic.app;

/** Builds the text stored inside each kind of QR code. */
final class QrContent {
    private QrContent() {}

    static String website(String s) {
        s = s.trim();
        return s.isEmpty() || s.contains("://") || s.contains(" ") || !s.contains(".")
                ? s : "https://" + s;
    }

    static String wifi(String network, String password) {
        String type = password.isEmpty() ? "nopass" : "WPA";
        return "WIFI:T:" + type + ";S:" + escapeWifi(network) + ";P:" + escapeWifi(password) + ";;";
    }

    static String contact(String name, String phone, String email, String company, String web) {
        StringBuilder b = new StringBuilder("BEGIN:VCARD\nVERSION:3.0\n");
        b.append("N:").append(escapeCard(name)).append(";;;;\n");
        b.append("FN:").append(escapeCard(name)).append('\n');
        if (!phone.isEmpty()) b.append("TEL:").append(escapeCard(phone)).append('\n');
        if (!email.isEmpty()) b.append("EMAIL:").append(escapeCard(email)).append('\n');
        if (!company.isEmpty()) b.append("ORG:").append(escapeCard(company)).append('\n');
        if (!web.isEmpty()) b.append("URL:").append(website(web)).append('\n');
        return b.append("END:VCARD").toString();
    }

    private static String escapeWifi(String s) {
        return s.replaceAll("([\\\\;,:\"])", "\\\\$1");
    }

    private static String escapeCard(String s) {
        return s.replaceAll("([\\\\;,])", "\\\\$1").replaceAll("\r?\n", "\\\\n");
    }
}
