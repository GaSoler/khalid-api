package com.khalid.auth.controller;

import static org.assertj.core.api.Assertions.assertThat;

import com.khalid.auth.service.RefreshCookies;
import com.khalid.support.AuthTestSupport;
import com.khalid.support.IntegrationTest;
import com.khalid.user.domain.Role;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.RepeatedTest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.client.RestTestClient;

@IntegrationTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class RefreshConcurrencyTest extends AuthTestSupport {

    @Value("${local.server.port}")
    int port;

    @RepeatedTest(20)
    void duasThreadsComOMesmoRefreshRotacionamUmaVezETodosOsTokensFicamRevogados() throws Exception {
        UUID user = createUser("race@khalid.test", Role.CUSTOMER);
        String raw = newRefreshToken(user);
        RestTestClient client = RestTestClient.bindToServer().baseUrl("http://localhost:" + port).build();

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        Callable<Integer> call = () -> {
            ready.countDown();
            go.await();
            return client.post().uri("/api/v1/auth/refresh")
                    .header(HttpHeaders.ORIGIN, props.frontendOrigin())
                    .header(HttpHeaders.COOKIE, RefreshCookies.NAME + "=" + raw)
                    .exchange()
                    .returnResult(String.class)
                    .getStatus().value();
        };

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> first = pool.submit(call);
            Future<Integer> second = pool.submit(call);
            ready.await();
            go.countDown();
            List<Integer> statuses = List.of(first.get(15, TimeUnit.SECONDS), second.get(15, TimeUnit.SECONDS));

            assertThat(statuses).containsExactlyInAnyOrder(200, 401);
        } finally {
            pool.shutdownNow();
        }
        // exatamente uma rotação (original + novo) e, ao final, nenhum token ativo
        assertThat(totalTokens(user)).isEqualTo(2);
        assertThat(activeTokens(user)).isZero();
    }
}
