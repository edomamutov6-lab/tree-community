package kg.ec.treecommunity.model;

/**
 * The "Host IP", "Port" and "Code" fields of the start screen, checked before connecting.
 * Each mistake gets its own message, so the user knows which field to fix.
 */
public record ConnectionInput(String host, int port, String code) {

    /**
     * @param joining true for "Join friend's garden" (host and code are needed),
     *                false for "Host my garden" (only the port is needed)
     * @throws IllegalArgumentException with a message for the user
     */
    public static ConnectionInput parse(String host, String port, String code, boolean joining) {
        String h = host == null ? "" : host.strip();
        String c = code == null ? "" : code.strip();
        int p;
        try {
            p = Integer.parseInt(port == null ? "" : port.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Port must be a number from 1 to 65535 (usually 4545).");
        }
        if (p < 1 || p > 65535) throw new IllegalArgumentException("Port must be a number from 1 to 65535 (usually 4545).");
        if (joining) {
            if (h.isEmpty()) throw new IllegalArgumentException("Enter your friend's IP address, e.g. 192.168.1.5.");
            if (!isIpv4(h) && !h.matches("[A-Za-z0-9][A-Za-z0-9.\\-]{0,62}")) {
                throw new IllegalArgumentException("\"" + h + "\" is not an IP address. It looks like 192.168.1.5.");
            }
            if (!c.matches("[0-9]{4}")) throw new IllegalArgumentException("The room code is 4 digits - ask your friend for it.");
        }
        return new ConnectionInput(h, p, c);
    }

    /** True for addresses like 192.168.1.5 (four numbers from 0 to 255). */
    public static boolean isIpv4(String text) {
        String[] parts = text.split("\\.", -1);
        if (parts.length != 4) return false;
        for (String part : parts) {
            if (!part.matches("[0-9]{1,3}") || Integer.parseInt(part) > 255) return false;
        }
        return true;
    }
}
