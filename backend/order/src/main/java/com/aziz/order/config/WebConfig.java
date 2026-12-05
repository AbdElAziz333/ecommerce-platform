package com.aziz.order.config;

import com.aziz.order.dto.request.CartOwner;
import com.aziz.order.util.exception.ApiException;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.List;

@Configuration
public class WebConfig implements WebMvcConfigurer, HandlerMethodArgumentResolver {
    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(this);
    }

    @Override
    public boolean supportsParameter(MethodParameter p) {
        return CartOwner.class.equals(p.getParameterType());
    }

    // the CartOwner constructor rejects requests with neither header
    @Override
    public Object resolveArgument(MethodParameter p, ModelAndViewContainer mav,
                                  NativeWebRequest request, WebDataBinderFactory f) {
        String user = request.getHeader("User-Id");
        Long userId;

        try {
            userId = user == null ? null : Long.valueOf(user);
        } catch (NumberFormatException e) {
            throw ApiException.badRequest("Invalid User-Id header");
        }

        return new CartOwner(userId, request.getHeader("Session-Id"));
    }
}