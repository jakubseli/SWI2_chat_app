package cz.chatapp.backend.config;

import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.service.SessionService;
import lombok.AllArgsConstructor;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * Lets a REST controller method take the logged-in user as a {@link UserToken} parameter.
 * A missing or unknown token in the Authorization header ends the request with 401.
 */
@Component
@AllArgsConstructor
public class LoggedInUserResolver implements HandlerMethodArgumentResolver {
    private final SessionService sessionService;

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType().equals(UserToken.class);
    }

    @Override
    public UserToken resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                     NativeWebRequest request, WebDataBinderFactory binderFactory) {
        return sessionService.require(request.getHeader(HttpHeaders.AUTHORIZATION));
    }
}
