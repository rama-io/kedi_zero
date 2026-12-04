package com.rama.kedi_zero.data;

import java.net.URI;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Works out which source a pasted URL belongs to and turns it into one canonical form.
 * Pure Java so it can be tested off-device.
 */
public final class SourceUrl {
    public static final String GITHUB = "github";
    public static final String GITLAB = "gitlab";
    public static final String CODEBERG = "codeberg";
    public static final String FDROID = "fdroid";

    private static final Pattern SEGMENT = Pattern.compile("^[A-Za-z0-9_.-]+$");
    private static final Pattern PACKAGE = Pattern.compile("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$");
    /** GitLab pages that follow the project path in a URL. */
    private static final Set<String> GITLAB_STOP = new HashSet<>(Arrays.asList(
            "-", "tree", "blob", "releases", "issues", "merge_requests", "tags", "commits", "raw", "pipelines", "wikis"));
    /** Hosts an apk may be downloaded from. */
    private static final Set<String> DOWNLOAD_HOSTS = new HashSet<>(Arrays.asList(
            "github.com", "gitlab.com", "codeberg.org", "f-droid.org"));

    private SourceUrl() {
    }

    public static final class Parsed {
        public final String type;
        /** Canonical url, the "route" stored on the entry. */
        public final String url;
        /** owner/repo, the full GitLab project path, or the F-Droid package name. */
        public final String path;
        /** A display name taken from the url. */
        public final String name;
        /** Package name when the url carries one (F-Droid), else empty. */
        public final String pkg;

        Parsed(String type, String url, String path, String name, String pkg) {
            this.type = type;
            this.url = url;
            this.path = path;
            this.name = name;
            this.pkg = pkg;
        }
    }

    /** The parsed source, or null when the host is unknown or the path is not an app page. */
    public static Parsed parse(String input) {
        if (input == null) return null;
        String s = input.trim();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '?' || c == '#') {
                s = s.substring(0, i);
                break;
            }
        }
        String lower = s.toLowerCase(Locale.ROOT);
        if (lower.startsWith("https://")) s = s.substring(8);
        else if (lower.startsWith("http://")) s = s.substring(7);
        if (s.contains("://")) return null;

        int slash = s.indexOf('/');
        if (slash <= 0) return null;
        String host = s.substring(0, slash).toLowerCase(Locale.ROOT);
        if (host.startsWith("www.")) host = host.substring(4);

        List<String> segs = new ArrayList<>();
        for (String part : s.substring(slash + 1).split("/")) {
            if (!part.isEmpty()) segs.add(part);
        }

        switch (host) {
            case "github.com":
                return gitHost(GITHUB, host, segs);
            case "codeberg.org":
                return gitHost(CODEBERG, host, segs);
            case "gitlab.com":
                return gitlab(segs);
            case "f-droid.org":
                return fdroid(segs);
            default:
                return null;
        }
    }

    private static Parsed gitHost(String type, String host, List<String> segs) {
        if (segs.size() < 2) return null;
        String owner = segs.get(0);
        String repo = stripGit(segs.get(1));
        if (!validSegment(owner) || !validSegment(repo)) return null;
        return new Parsed(type, "https://" + host + "/" + owner + "/" + repo, owner + "/" + repo, repo, "");
    }

    private static Parsed gitlab(List<String> segs) {
        List<String> path = new ArrayList<>();
        for (String seg : segs) {
            if (GITLAB_STOP.contains(seg)) break;
            path.add(seg);
        }
        if (path.size() < 2) return null;
        path.set(path.size() - 1, stripGit(path.get(path.size() - 1)));
        for (String seg : path) {
            if (!validSegment(seg)) return null;
        }
        StringBuilder sb = new StringBuilder();
        for (String seg : path) {
            if (sb.length() > 0) sb.append('/');
            sb.append(seg);
        }
        String joined = sb.toString();
        return new Parsed(GITLAB, "https://gitlab.com/" + joined, joined, path.get(path.size() - 1), "");
    }

    private static Parsed fdroid(List<String> segs) {
        int at = segs.indexOf("packages");
        if (at < 0 || at + 1 >= segs.size()) return null;
        String pkg = segs.get(at + 1);
        if (!isValidPackage(pkg)) return null;
        String name = pkg.substring(pkg.lastIndexOf('.') + 1);
        return new Parsed(FDROID, "https://f-droid.org/packages/" + pkg, pkg, name, pkg);
    }

    private static String stripGit(String repo) {
        return repo.endsWith(".git") ? repo.substring(0, repo.length() - 4) : repo;
    }

    /** The segment ends up in an API path, so dot segments and odd characters are refused. */
    private static boolean validSegment(String seg) {
        return !seg.isEmpty() && !seg.equals(".") && !seg.equals("..") && SEGMENT.matcher(seg).matches();
    }

    public static boolean isValidPackage(String pkg) {
        return pkg != null && PACKAGE.matcher(pkg).matches();
    }

    /** Canonical url or null. */
    public static String normalize(String input) {
        Parsed p = parse(input);
        return p == null ? null : p.url;
    }

    /** Group title for a source type. */
    public static String label(String type) {
        if (GITHUB.equals(type)) return "GitHub";
        if (GITLAB.equals(type)) return "GitLab";
        if (CODEBERG.equals(type)) return "Codeberg";
        if (FDROID.equals(type)) return "F-Droid";
        return "Other";
    }

    /** owner/repo style label, or the input itself when it cannot be parsed. */
    public static String shortName(String input) {
        Parsed p = parse(input);
        return p == null ? String.valueOf(input) : p.path;
    }

    /** Only https downloads from the known hosts are allowed. */
    public static boolean isTrustedDownload(String url) {
        if (url == null) return false;
        try {
            URI uri = new URI(url);
            return "https".equalsIgnoreCase(uri.getScheme())
                    && uri.getHost() != null
                    && DOWNLOAD_HOSTS.contains(uri.getHost().toLowerCase(Locale.ROOT));
        } catch (Exception e) {
            return false;
        }
    }
}
