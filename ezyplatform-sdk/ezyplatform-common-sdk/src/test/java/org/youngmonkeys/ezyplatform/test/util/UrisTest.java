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

package org.youngmonkeys.ezyplatform.test.util;

import com.tvd12.test.assertion.Asserts;
import org.testng.annotations.DataProvider;
import org.testng.annotations.Test;
import org.youngmonkeys.ezyplatform.util.Uris;

import javax.servlet.http.HttpServletRequest;
import java.lang.reflect.Constructor;
import java.net.URI;
import java.util.Arrays;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.youngmonkeys.ezyplatform.util.Uris.isSslDomain;
import static org.youngmonkeys.ezyplatform.util.Uris.uriStartsWith;

public class UrisTest {

    private static final List<String> SITE_HOSTS = Arrays.asList(
        "shop.example.com",
        "www.shop.example.com"
    );

    @Test
    public void resolveUrlTest() {
        Asserts.assertEquals(
            Uris.resolveUrl("x/", "a/b/c/"),
            "x/a/b/c/"
        );
        Asserts.assertEquals(
            Uris.resolveUrl("x", "a/b/c/"),
            "x/a/b/c/"
        );
        Asserts.assertEquals(
            Uris.resolveUrl("x/", "/a/b/c/"),
            "x/a/b/c/"
        );
        Asserts.assertEquals(
            Uris.resolveUrl("x", "/a/b/c/"),
            "x/a/b/c/"
        );
        Asserts.assertEquals(
            Uris.resolveUrl("x/", "/"),
            "x/"
        );
    }

    @Test
    public void getSiteName() {
        Asserts.assertEquals(
            Uris.getSiteName("http://youngmonkeys.org"),
            "Youngmonkeys"
        );
        Asserts.assertEquals(
            Uris.getSiteName("", "Admin"),
            "Admin"
        );
        Asserts.assertEquals(
            Uris.getSiteName("http://localhost:8080", ""),
            "Localhost"
        );
        Asserts.assertEquals(
            Uris.getSiteName("http://youngmonkeys.org:8080", ""),
            "Youngmonkeys"
        );
        Asserts.assertEquals(
            Uris.getSiteName("http://youngmonkeys.org", ""),
            "Youngmonkeys"
        );
        Asserts.assertEquals(
            Uris.getSiteName("http://admin.youngmonkeys.org", ""),
            "Youngmonkeys"
        );
        Asserts.assertEquals(
            Uris.getSiteName("youngmonkeys.org:8080", ""),
            "Youngmonkeys"
        );
        Asserts.assertEquals(
            Uris.getSiteName("admin.youngmonkeys.org:8080", ""),
            "Youngmonkeys"
        );
    }

    @Test
    public void getFileExtensionInUrlTest() {
        Asserts.assertEquals(
            Uris.getFileExtensionInUrl("https://hello.world/abc.jpg"),
            "jpg"
        );
        Asserts.assertEquals(
            Uris.getFileExtensionInUrl("https://hello.world/abc.01234567890123456789"),
            "0123456789012345"
        );
        Asserts.assertNull(
            Uris.getFileExtensionInUrl("https://hello.world/abc.")
        );
        Asserts.assertNull(
            Uris.getFileExtensionInUrl("https://hello.world/abc")
        );
        Asserts.assertNull(
            Uris.getFileExtensionInUrl(null)
        );
        Asserts.assertNull(Uris.getFileExtensionInUrl("abc"));
        Asserts.assertEquals(
            Uris.getFileExtensionInUrl("https://scontent.fhan2-3.fna.fbcdn.net/v/t1.6435-9/130865829_3624731430883679_313484451003519932_n.jpg?_nc_cat=108&ccb=1-7&_nc_sid=1d70fc&_nc_eui2=AeH_FXQlED9X5uNzBLW8xfSzX8q6x63I8kpfyrrHrcjyStgx92yZYSOS1pP37zNu8Kl5xk5S7FwSVCoE62bKxHt3&_nc_ohc=3v6deKSRaZIQ7kNvwG2_jH8&_nc_oc=Adqf6X08eMZy3LnNbGB9JSZHTU_tU_cefChY3mOigUHbHIwA7fHn8_HmlWKhUoVF4gQ&_nc_zt=23&_nc_ht=scontent.fhan2-3.fna&_nc_gid=g49LZ-O-2_iqg4MD-hhyGQ&_nc_ss=7a3a8&oh=00_Af3hdykopSaMkztdAd9DB1Sq6RG1h2o4fXAwHD5NeHTQ8Q&oe=6A0BE50C"),
            "jpg"
        );
    }

    @Test
    public void uriStartsWithTest() {
        // given
        // when
        // then
        Asserts.assertTrue(uriStartsWith("/hello", "/hello"));
        Asserts.assertTrue(uriStartsWith("/hello", "hello"));
        Asserts.assertTrue(uriStartsWith("/hello/world", "hello"));
        Asserts.assertTrue(uriStartsWith("/hello/world", "/hello"));
        Asserts.assertFalse(uriStartsWith("/hellos", "hello"));
        Asserts.assertFalse(uriStartsWith("/hellos", "/hello"));
    }

    @Test
    public void isSslDomainTest() {
        Asserts.assertTrue(isSslDomain("https://youngmonkeys.org"));
        Asserts.assertTrue(isSslDomain("https://admin.youngmonkeys.org/path"));
        Asserts.assertFalse(isSslDomain("http://youngmonkeys.org"));
        Asserts.assertFalse(isSslDomain("https://127.0.0.1"));
        Asserts.assertFalse(isSslDomain("https://127.0.0.256"));
        Asserts.assertFalse(isSslDomain("https://[2001:db8::1]"));
        Asserts.assertFalse(isSslDomain("https://[2001:db8::zzzz]"));
        Asserts.assertFalse(isSslDomain("https:///youngmonkeys.org"));
        Asserts.assertFalse(isSslDomain(null));
    }

    @Test
    public void addQueryParameterTest() throws Exception {
        // given
        // when
        // then
        Asserts.assertEquals(
            Uris.addQueryParameter("/hello", "name", "value"),
            "/hello?name=value"
        );
        Asserts.assertEquals(
            Uris.addQueryParameter("/hello?foo=bar", "name", "value"),
            "/hello?foo=bar&name=value"
        );
        Asserts.assertEquals(
            Uris.addQueryParameter("/hello?", "name", "value"),
            "/hello?name=value"
        );
        Asserts.assertEquals(
            Uris.addQueryParameter("/hello?foo=bar&", "name", "value"),
            "/hello?foo=bar&name=value"
        );
        Asserts.assertEquals(
            Uris.addQueryParameter("/hello", "full name", "hello world"),
            "/hello?full+name=hello+world"
        );
        Asserts.assertEquals(
            Uris.addQueryParameter("/hello", "redirect", "https://youngmonkeys.org/a?b=c&d=e"),
            "/hello?redirect=https%3A%2F%2Fyoungmonkeys.org%2Fa%3Fb%3Dc%26d%3De"
        );
        Asserts.assertEquals(
            Uris.addQueryParameter("/hello", "name", null),
            "/hello"
        );
        Asserts.assertEquals(
            Uris.addQueryParameter("/hello", "name", ""),
            "/hello"
        );
        Asserts.assertEquals(
            Uris.addQueryParameter("/hello", "name", " "),
            "/hello"
        );
    }

    @Test
    public void querySeparatorTest() {
        // given
        // when
        // then
        Asserts.assertEquals(
            Uris.querySeparator("/hello"),
            "?"
        );
        Asserts.assertEquals(
            Uris.querySeparator("/hello?foo=bar"),
            "&"
        );
        Asserts.assertEquals(
            Uris.querySeparator("/hello?"),
            ""
        );
        Asserts.assertEquals(
            Uris.querySeparator("/hello?foo=bar&"),
            ""
        );
    }

    @Test
    public void isSameOriginOrRelativeTest() {
        // given
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getScheme()).thenReturn("https");
        when(request.getServerName()).thenReturn("youngmonkeys.org");
        when(request.getServerPort()).thenReturn(443);

        // when
        // then
        Asserts.assertTrue(
            Uris.isSameOriginOrRelative(request, "/hello")
        );
        Asserts.assertTrue(
            Uris.isSameOriginOrRelative(
                request,
                "https://youngmonkeys.org/hello"
            )
        );
        Asserts.assertTrue(
            Uris.isSameOriginOrRelative(
                request,
                "HTTPS://YOUNGMONKEYS.ORG/hello"
            )
        );
        Asserts.assertFalse(
            Uris.isSameOriginOrRelative(
                request,
                "http://youngmonkeys.org/hello"
            )
        );
        Asserts.assertFalse(
            Uris.isSameOriginOrRelative(
                request,
                "https://admin.youngmonkeys.org/hello"
            )
        );
        Asserts.assertFalse(
            Uris.isSameOriginOrRelative(
                request,
                "https://youngmonkeys.org:8443/hello"
            )
        );
        Asserts.assertFalse(
            Uris.isSameOriginOrRelative(request, "://invalid")
        );

        verify(request, times(5)).getScheme();
        verify(request, times(4)).getServerName();
        verify(request, times(3)).getServerPort();
        verifyNoMoreInteractions(request);
    }

    @Test
    public void toRelativeUrlTest() {
        // given
        // when
        // then
        Asserts.assertEquals(
            Uris.toRelativeUrl("/hello?name=value"),
            "/hello?name=value"
        );
        Asserts.assertEquals(
            Uris.toRelativeUrl("https://youngmonkeys.org/hello?name=value"),
            "/hello?name=value"
        );
        Asserts.assertEquals(
            Uris.toRelativeUrl("https://youngmonkeys.org"),
            "/"
        );
        Asserts.assertEquals(
            Uris.toRelativeUrl("https://youngmonkeys.org?name=value"),
            "/?name=value"
        );
        Asserts.assertEquals(
            Uris.toRelativeUrl("://invalid"),
            "/"
        );
    }

    @Test
    public void getPortTest() throws Exception {
        // given
        // when
        // then
        Asserts.assertEquals(
            Uris.getPort(new URI("https://youngmonkeys.org")),
            443
        );
        Asserts.assertEquals(
            Uris.getPort(new URI("http://youngmonkeys.org")),
            80
        );
        Asserts.assertEquals(
            Uris.getPort(new URI("https://youngmonkeys.org:8443")),
            8443
        );
        Asserts.assertEquals(
            Uris.getPort(new URI("ftp://youngmonkeys.org")),
            80
        );
    }

    @Test
    public void normalizeUrlTest() {
        // given
        // when
        // then
        Asserts.assertEquals(
            Uris.normalizeUrl("https://youngmonkeys.org/"),
            "https://youngmonkeys.org"
        );
        Asserts.assertEquals(
            Uris.normalizeUrl("https://youngmonkeys.org"),
            "https://youngmonkeys.org"
        );
    }

    @Test
    public void constructorTest() throws Exception {
        // given
        Constructor<Uris> constructor = Uris.class.getDeclaredConstructor();
        constructor.setAccessible(true);

        // when
        Uris actual = constructor.newInstance();

        // then
        Asserts.assertNotNull(actual);
    }

    @DataProvider
    public Object[][] redirectUrlData() {
        return new Object[][] {
            {null, null},
            {"  ", null},
            {" /landing ", "/landing"},
            {"/landing?a=1#buy", "/landing?a=1#buy"},
            {"/s\u00e1ch", "/s%C3%A1ch"},
            {"https://other.example.com/item", "https://other.example.com/item"},
            {"HTTP://other.example.com", "HTTP://other.example.com"},
            {"https://other.example.com/a#buy", "https://other.example.com/a#buy"},
            {"landing", null},
            {"/a b", null},
            {"/%2Fevil.example.com", null},
            {"https://user:pass@other.example.com/item", null},
            {"//evil.example.com/item", null},
            {"///evil.example.com", null},
            {"/\\evil.example.com", null},
            {"javascript:alert(1)", null},
            {"ftp://other.example.com/item", null},
            {"https:///item", null},
            {"/landing\r\nSet-Cookie: a=b", null}
        };
    }

    @Test(dataProvider = "redirectUrlData")
    public void toRedirectUrlTest(String url, String expected) {
        Asserts.assertEquals(Uris.toRedirectUrl(url), expected);
    }

    @DataProvider
    public Object[][] queryData() {
        return new Object[][] {
            {"/landing", null, "/landing"},
            {"/landing", "", "/landing"},
            {"/landing", "utm_source=fb", "/landing?utm_source=fb"},
            {"/landing?", "utm_source=fb", "/landing?utm_source=fb"},
            {"/landing?a=1", "utm_source=fb", "/landing?a=1&utm_source=fb"},
            {"/landing#buy", "utm_source=fb", "/landing?utm_source=fb#buy"}
        };
    }

    @Test(dataProvider = "queryData")
    public void appendQueryStringTest(
        String url,
        String queryString,
        String expected
    ) {
        Asserts.assertEquals(
            Uris.appendQueryString(url, queryString),
            expected
        );
    }

    @DataProvider
    public Object[][] samePageData() {
        return new Object[][] {
            {"/products/a", "/products/a", true},
            {"/products/a/", "/products/a", true},
            {"/products/a?x=1#y", "/products/a", true},
            {"/products/s%C3%A1ch", "/products/s\u00e1ch", true},
            {"https://shop.example.com/products/a", "/products/a", true},
            {"http://WWW.shop.example.com/products/a", "/products/a", true},
            {"https://other.example.com/products/a", "/products/a", false},
            {"/products/a", "/ecommerce/products/a", false},
            {"/landing", "/products/a", false},
            {"https://shop.example.com", "/", true},
            {null, "/", false},
            {"/a b", "/a b", false}
        };
    }

    @Test(dataProvider = "samePageData")
    public void isSamePageTest(
        String url,
        String requestUri,
        boolean expected
    ) {
        Asserts.assertEquals(
            Uris.isSamePage(url, requestUri, SITE_HOSTS),
            expected
        );
    }

    @Test
    public void getHostTest() {
        Asserts.assertEquals(
            Uris.getHost(" https://shop.example.com:8443/a "),
            "shop.example.com"
        );
        Asserts.assertNull(Uris.getHost("/a"));
        Asserts.assertNull(Uris.getHost("https://a b"));
        Asserts.assertNull(Uris.getHost(null));
    }

    @Test
    public void getNormalizedPathTest() {
        Asserts.assertEquals(Uris.getNormalizedPath("/a/b/?x=1#y"), "/a/b");
        Asserts.assertEquals(Uris.getNormalizedPath("/s%C3%A1ch"), "/s\u00e1ch");
        Asserts.assertEquals(Uris.getNormalizedPath("https://a.com"), "/");
        Asserts.assertEquals(Uris.getNormalizedPath("/"), "/");
        Asserts.assertEquals(Uris.getNormalizedPath("/a b/"), "/a b");
    }
}
