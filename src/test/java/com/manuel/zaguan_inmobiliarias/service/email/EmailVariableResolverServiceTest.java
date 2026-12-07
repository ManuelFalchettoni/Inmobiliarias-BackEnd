package com.manuel.zaguan_inmobiliarias.service.email;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EmailVariableResolverServiceTest {

    private final EmailVariableResolverService service = new EmailVariableResolverService();

    @Test
    void replacesVariablesAndLeavesMissingOnesEmpty() {
        assertEquals("Hola Ana, ", service.resolve("Hola {{ name }}, {{other}}", Map.of("name", "Ana")));
    }

    @Test
    void valuesWithRegexCharactersAreLiteral() {
        assertEquals("Total $1\\", service.resolve("Total {{price}}", Map.of("price", "$1\\")));
    }

    @Test
    void resolveHtmlEscapesValuesButNotTheTemplate() {
        assertEquals("<p>&lt;script&gt;</p>", service.resolveHtml("<p>{{message}}</p>", Map.of("message", "<script>")));
    }

    @Test
    void resolveDoesNotEscape() {
        assertEquals("<b>", service.resolve("{{message}}", Map.of("message", "<b>")));
    }
}
