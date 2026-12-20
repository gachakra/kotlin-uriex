import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;

class NativeUriProbe {
    public static void main(String[] args) {
        System.out.println(Runtime.version() + " / " + System.getProperty("java.vendor"));
        for (String input : List.of(
            "HTTPS://Reader@Example.COM:00443/Orders?flag#", "https://example.com:", "https://example.com:0",
            "https://example.com:65536", "https://example.com:2147483648", "https://example.com:000000000000000443",
            "https://[2001:0DB8::1]:00443/", "https://[v1.a]/", "https://exa%6Dple.com/",
            "https://例.example/", "https://_service.example/", "http:foo", "//example.com/a", "/a", "a:b",
            "?", "#", "", "https://example.com?", "/a//../b", "/a/%2e%2e/b", "/a//b/",
            "/a%2Fb", "?x=a+b&y=%FF&z=%00", "?x=%FE", "http:///a", "//", "///a", "/a?b#c",
            "/a\u0000", "/%GG", "/%2", "/a b", "/\ud800", "/é"
        )) {
            try {
                URI u = new URI(input);
                System.out.printf("input=%s | native=%s | scheme=%s | authority=%s | host=%s | port=%d | user=%s | path=%s | query=%s | fragment=%s | opaque=%s%n",
                    escaped(input), escaped(u.toString()), escaped(u.getScheme()), escaped(u.getRawAuthority()), escaped(u.getHost()), u.getPort(),
                    escaped(u.getRawUserInfo()), escaped(u.getRawPath()), escaped(u.getRawQuery()), escaped(u.getRawFragment()), u.isOpaque());
            } catch (URISyntaxException e) {
                System.out.println("input=" + escaped(input) + " | rejected=URISyntaxException");
            }
        }
        URI base = URI.create("https://example.com/a/b?old=1");
        for (String ref : List.of("?new=1", "", "#top", "../c")) {
            System.out.println("resolve " + escaped(ref) + " -> " + base.resolve(ref));
        }
        System.out.println("normalize /a//../b -> " + URI.create("/a//../b").normalize());
        System.out.println("raw equality -> " + URI.create("HTTPS://EXAMPLE.com/%7e").equals(URI.create("https://example.com/%7E")));
        System.out.println("component constructor -> " + newUri());
        System.out.println("invalid octets equal as decoded text -> " + URI.create("?x=%FF").getQuery().equals(URI.create("?x=%FE").getQuery()));
    }

    private static String newUri() {
        try {
            return new URI("https", "example.com", "/a%2Fb", "x=%FF", null).toString();
        } catch (URISyntaxException e) {
            throw new AssertionError(e);
        }
    }

    private static String escaped(String value) {
        if (value == null) return "<absent>";
        StringBuilder result = new StringBuilder();
        for (char c : value.toCharArray()) {
            if (c < 32 || c > 126) result.append(String.format("\\u%04X", (int)c));
            else result.append(c);
        }
        return "\"" + result + "\"";
    }
}
