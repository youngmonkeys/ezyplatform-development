/*
 * Copyright 2022 youngmonkeys.org
 * 
 * Licensed under the ezyplatform, Version 1.0.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * 
 *     https://youngmonkeys.org/licenses/ezyplatform-1.0.0.txt
 * 
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
*/

package org.youngmonkeys.ezyplatform.util;

import com.tvd12.ezyfox.io.EzyStrings;

import javax.servlet.http.HttpServletRequest;
import java.io.UnsupportedEncodingException;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.URLEncoder;
import java.util.Collection;

import static com.tvd12.ezyfox.io.EzyStrings.EMPTY_STRING;
import static com.tvd12.ezyfox.io.EzyStrings.UTF_8;
import static com.tvd12.ezyfox.io.EzyStrings.isBlank;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.HTTPS;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.MAX_FILE_EXTENSION_LENGTH;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.NULL_STRING;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.PREFIX_HTTPS_URL;
import static org.youngmonkeys.ezyplatform.constant.CommonConstants.ZERO;
import static org.youngmonkeys.ezyplatform.validator.DefaultValidator.isValidReturnUrl;

public final class Uris {

    private Uris() {}

    public static String resolveUrl(
        String root,
        String path
    ) {
        if (root.endsWith("/")) {
            if (path.startsWith("/")) {
                if (path.length() == 1) {
                    return root;
                }
                return  root + path.substring(1);
            } else {
                return root + path;
            }
        } else {
            if (path.startsWith("/")) {
                return root + path;
            } else {
                return root + '/' + path;
            }
        }
    }

    public static boolean uriStartsWith(
        String uri,
        String prefix
    ) {
        String compareUri = prefix.startsWith("/")
            ? prefix
            : "/" + prefix;
        if (uri.equals(compareUri)) {
            return true;
        }
        String compareUriPrefix = compareUri + "/";
        return uri.startsWith(compareUriPrefix);
    }

    public static String getSiteName(
        String siteUrl
    ) {
        return getSiteName(siteUrl, EMPTY_STRING);
    }

    public static String getSiteName(
        String siteUrl,
        String defaultValue
    ) {
        if (isBlank(siteUrl)) {
            return defaultValue;
        }
        int lastDotIndex = siteUrl.lastIndexOf('.');
        String host = siteUrl;
        if (lastDotIndex > 0) {
            host = host.substring(0, lastDotIndex);
        }
        int dotIndex = host.lastIndexOf('.');
        if (dotIndex >= 0) {
            host = host.substring(dotIndex + 1);
        }
        int slashIndex = host.lastIndexOf('/');
        if (slashIndex >= 0) {
            host = host.substring(slashIndex + 1);
        }
        int colonIndex = host.lastIndexOf(':');
        if (colonIndex >= 0) {
            host = host.substring(0, colonIndex);
        }
        return EzyStrings.toDisplayName(host);
    }

    public static String getFileExtensionInUrl(
        String url
    ) {
        if (isBlank(url)) {
            return null;
        }
        int length = url.indexOf('?');
        if (length < 0) {
            length = url.length();
        }
        int index = -1;
        for (int i = length - 1; i >= 0; --i) {
            char ch = url.charAt(i);
            if (ch == '.') {
                index = i + 1;
                break;
            }
            if (ch == '/') {
                break;
            }
        }
        if (index < 0 || index >= length) {
            return null;
        }
        int extensionLength = length - index;
        if (extensionLength > MAX_FILE_EXTENSION_LENGTH) {
            extensionLength = MAX_FILE_EXTENSION_LENGTH;
        }
        return url.substring(index, index + extensionLength);
    }

    public static boolean isSslDomain(
        String domain
    ) {
        if (isBlank(domain) || !domain.startsWith(PREFIX_HTTPS_URL)) {
            return false;
        }
        try {
            String host = new URI(domain).getHost();
            return !isBlank(host)
                && !isIpHost(host);
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean isIpHost(
        String host
    ) {
        return isIpv4Host(host)
            || isIpv6Host(host);
    }

    private static boolean isIpv4Host(
        String host
    ) {
        String[] items = host.split("\\.");
        if (items.length != 4) {
            return false;
        }
        for (String item : items) {
            if (isBlank(item) || !item.matches("\\d{1,3}")) {
                return false;
            }
            int value = Integer.parseInt(item);
            if (value < 0 || value > 255) {
                return false;
            }
        }
        return true;
    }

    private static boolean isIpv6Host(
        String host
    ) {
        String normalizedHost = host;
        if (host.startsWith("[") && host.endsWith("]")) {
            normalizedHost = host.substring(1, host.length() - 1);
        }
        if (isBlank(normalizedHost)) {
            return false;
        }
        for (int i = 0; i < normalizedHost.length(); ++i) {
            char ch = normalizedHost.charAt(i);
            if (Character.digit(ch, 16) >= 0
                || ch == ':'
                || ch == '.'
                || ch == '%'
            ) {
                continue;
            }
            return false;
        }
        try {
            return InetAddress.getByName(normalizedHost)
                instanceof Inet6Address;
        } catch (Exception e) {
            return false;
        }
    }

    public static String addQueryParameter(
        String uri,
        String name,
        String value
    ) throws Exception {
        if (isBlank(value)) {
            return uri;
        }
        return uri
            + querySeparator(uri)
            + URLEncoder.encode(name, UTF_8)
            + "="
            + URLEncoder.encode(value, UTF_8);
    }

    public static String urlEncode(
        String value
    ) {
        try {
            return URLEncoder.encode(value, UTF_8);
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    public static String urlEncodeOrOriginal(
        String value
    ) {
        if (value == null) {
            return null;
        }
        try {
            return URLEncoder.encode(value, UTF_8);
        } catch (Exception e) {
            return value;
        }
    }

    public static String querySeparator(
        String uri
    ) {
        if (uri.endsWith("?") || uri.endsWith("&")) {
            return "";
        }
        return uri.contains("?") ? "&" : "?";
    }

    public static boolean isSameOriginOrRelative(
        HttpServletRequest request,
        String url
    ) {
        if (url.startsWith("/")) {
            return Boolean.TRUE;
        }
        try {
            URI uri = new URI(url);
            return request.getScheme().equalsIgnoreCase(uri.getScheme())
                && request.getServerName().equalsIgnoreCase(uri.getHost())
                && request.getServerPort() == getPort(uri);
        } catch (Exception e) {
            return Boolean.FALSE;
        }
    }

    public static String toRelativeUrl(
        String url
    ) {
        if (url.startsWith("/")) {
            return url;
        }
        try {
            URI uri = new URI(url);
            String path = uri.getRawPath();
            String query = uri.getRawQuery();
            return (isBlank(path) ? "/" : path) +
                (isBlank(query) ? "" : "?" + query);
        } catch (Exception e) {
            return "/";
        }
    }

    public static int getPort(
        URI uri
    ) {
        int port = uri.getPort();
        if (port > ZERO) {
            return port;
        }
        String scheme = uri.getScheme();
        return HTTPS.equalsIgnoreCase(scheme) ? 443 : 80;
    }

    public static String normalizeUrl(String url) {
        return url.endsWith("/")
            ? url.substring(0, url.length() - 1)
            : url;
    }

    public static String toRedirectUrl(String url) {
        if (isBlank(url)) {
            return NULL_STRING;
        }
        String trimmedUrl = url.trim();
        URI uri = parseUriOrNull(trimmedUrl);
        return uri != null && isValidReturnUrl(removeFragment(trimmedUrl))
            ? uri.toASCIIString()
            : NULL_STRING;
    }

    public static String removeFragment(String url) {
        int index = url.indexOf('#');
        return index < 0 ? url : url.substring(0, index);
    }

    public static String appendQueryString(
        String url,
        String queryString
    ) {
        if (isBlank(queryString)) {
            return url;
        }
        String base = removeFragment(url);
        String fragment = url.substring(base.length());
        return base + querySeparator(base) + queryString + fragment;
    }

    public static boolean isSamePage(
        String url,
        String requestUri,
        Collection<String> siteHosts
    ) {
        URI uri = parseUriOrNull(url);
        if (uri == null) {
            return Boolean.FALSE;
        }
        String host = uri.getHost();
        boolean sameSite = host == null
            || siteHosts.stream().anyMatch(host::equalsIgnoreCase);
        return sameSite
            && getNormalizedPath(url).equals(getNormalizedPath(requestUri));
    }

    public static String getHost(String url) {
        URI uri = parseUriOrNull(url);
        return uri == null ? NULL_STRING : uri.getHost();
    }

    public static String getNormalizedPath(String url) {
        URI uri = parseUriOrNull(url);
        String path = uri == null ? url : uri.getPath();
        return isBlank(path) || path.equals("/")
            ? "/"
            : normalizeUrl(path);
    }

    public static URI parseUriOrNull(String url) {
        if (isBlank(url)) {
            return null;
        }
        try {
            return new URI(url.trim());
        } catch (Exception e) {
            return null;
        }
    }
}
