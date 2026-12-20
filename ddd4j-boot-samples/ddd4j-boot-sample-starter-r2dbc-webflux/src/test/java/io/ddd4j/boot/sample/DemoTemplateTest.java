package io.ddd4j.boot.sample;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockServletContext;
import org.thymeleaf.context.WebContext;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;
import org.thymeleaf.web.servlet.JakartaServletWebApplication;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 渲染示例首页，校验会话值的转义和应用属性的展示范围。
 */
class DemoTemplateTest {

    @Test
    void rendersOnlyNamedAttributes() {
        MockServletContext servlet = new MockServletContext();
        servlet.setAttribute("myContextAttribute", "example-only");
        servlet.setAttribute("internal", "must-remain-private");
        MockHttpServletRequest request = new MockHttpServletRequest(servlet);
        request.getSession().setAttribute("mySessionAttribute", "<order>");
        WebContext context = new WebContext(JakartaServletWebApplication.buildApplication(servlet)
                .buildExchange(request, new MockHttpServletResponse()));

        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setCharacterEncoding(StandardCharsets.UTF_8.name());
        SpringTemplateEngine engine = new SpringTemplateEngine();
        engine.setTemplateResolver(resolver);
        String page = engine.process("templates/html/demo/index.html", context);
        assertTrue(page.contains("&lt;order&gt;"));
        assertTrue(page.contains("example-only"));
        assertFalse(page.contains("must-remain-private"));
    }
}
