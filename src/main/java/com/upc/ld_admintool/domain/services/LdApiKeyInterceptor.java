package com.upc.ld_admintool.domain.services;

import org.springframework.http.HttpRequest;
import org.springframework.http.client.ClientHttpRequestExecution;
import org.springframework.http.client.ClientHttpRequestInterceptor;
import org.springframework.http.client.ClientHttpResponse;

import java.io.IOException;

/** Adds the service-to-service API key to the calls to Learning Dashboard, LD Eval and LD Connect. */
class LdApiKeyInterceptor implements ClientHttpRequestInterceptor {
    private final String apiKey;

    LdApiKeyInterceptor(String apiKey) {
        this.apiKey = apiKey;
    }

    @Override
    public ClientHttpResponse intercept(HttpRequest request,
                                        byte[] body,
                                        ClientHttpRequestExecution execution) throws IOException {
        request.getHeaders().set(LDService.LD_API_KEY_HEADER, apiKey);
        return execution.execute(request, body);
    }
}
