package com.recipeplatform.util;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/** Unit tests for {@link HtmlUtil}. */
class HtmlUtilTest {

    @Test
    void escEscapesXssPayloadsAndSpecialCharacters() {
        String payload = "<script>alert(\"xss\" & 'test')</script>";
        assertEquals(
                "&lt;script&gt;alert(&quot;xss&quot; &amp; &#39;test&#39;)&lt;/script&gt;",
                HtmlUtil.esc(payload));
    }

    @Test
    void escHandlesNullAndPlainText() {
        assertEquals("", HtmlUtil.esc(null));
        assertEquals("", HtmlUtil.esc(""));
        assertEquals("Simple Recipe Title 123", HtmlUtil.esc("Simple Recipe Title 123"));
    }
}
