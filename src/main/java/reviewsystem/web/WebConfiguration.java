
package reviewsystem.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.server.ResponseStatusException;

import java.util.Set;

@Configuration(proxyBeanMethods = false)
class WebConfiguration implements WebMvcConfigurer {
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
                // 跨站表单不能附加此自定义请求头。应用未开启跨源访问。
                response.setHeader("Cache-Control", "no-store");
                if (!Set.of("GET", "HEAD", "OPTIONS").contains(request.getMethod())
                        && !"1".equals(request.getHeader("X-Review-Request"))) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "缺少 X-Review-Request 请求头");
                }
                return true;
            }
        }).addPathPatterns("/api/**");
    }
}
