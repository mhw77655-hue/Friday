package ai.friday.assistant.business

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BusinessSiteArtifactPathPolicyTest {
    @Test
    fun acceptsOnlyBoundedRelativeStaticPaths() {
        BusinessSiteArtifactPathPolicy.validateRelativePath("index.html")
        BusinessSiteArtifactPathPolicy.validateRelativePath("assets/hero.webp")
        BusinessSiteArtifactPathPolicy.validateRelativePath("styles/main.css")

        listOf(
            "../secret.html",
            "/etc/passwd.html",
            "assets/../../secret.html",
            "assets\\secret.html",
            "assets/%2e%2e/secret.html",
            ".hidden.html",
            "script.js",
            "index.html.tmp"
        ).forEach { path ->
            assertFalse(
                "Path should be rejected: $path",
                runCatching { BusinessSiteArtifactPathPolicy.validateRelativePath(path) }.isSuccess
            )
        }
    }

    @Test
    fun blocksActiveHtmlAndRemoteSubresourcesButAllowsOwnerFacingLinks() {
        val safe = """
            <!doctype html>
            <html><head><title>Local preview</title>
            <link rel="stylesheet" href="styles/main.css"></head>
            <body><img src="assets/hero.webp">
            <a href="https://example.com">Visit</a>
            <a href="mailto:hello@example.com">Email</a></body></html>
        """.trimIndent()
        BusinessSiteArtifactPathPolicy.validateTextContent("text/html", safe)

        listOf(
            "<script>alert(1)</script>",
            "<img src=x onerror=alert(1)>",
            "<a href='javascript:alert(1)'>x</a>",
            "<img src='https://tracker.example/pixel.png'>",
            "<iframe src='https://example.com'></iframe>",
            "<meta http-equiv='refresh' content='0;url=https://example.com'>",
            "<form action='https://example.com'><input></form>"
        ).forEach { html ->
            assertFalse(
                "Active or remote HTML should be rejected: $html",
                runCatching { BusinessSiteArtifactPathPolicy.validateTextContent("text/html", html) }.isSuccess
            )
        }
    }

    @Test
    fun blocksUnsafeCssAndRemoteSvgReferences() {
        listOf(
            "@import url(https://example.com/x.css);",
            "body { background: url('https://example.com/x.png'); }",
            "div { width: expression(alert(1)); }"
        ).forEach { css ->
            assertFalse(
                "Unsafe CSS should be rejected: $css",
                runCatching { BusinessSiteArtifactPathPolicy.validateTextContent("text/css", css) }.isSuccess
            )
        }

        assertFalse(
            runCatching {
                BusinessSiteArtifactPathPolicy.validateTextContent(
                    "image/svg+xml",
                    "<svg><image href='https://example.com/a.png'/></svg>"
                )
            }.isSuccess
        )
        assertTrue(BusinessSiteArtifactPathPolicy.isTextMimeType("image/svg+xml"))
        assertEquals("text/html", BusinessSiteArtifactPathPolicy.mimeTypeFor("index.html"))
    }
}
