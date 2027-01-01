package com.yassirrijali.bankingbackend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.util.LinkedMultiValueMap;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Exercises the API over real HTTP, as the Angular app does. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class BankingApiTests {

    @Autowired
    private TestRestTemplate http;
    @Autowired
    private ObjectMapper json;

    private String admin;
    private String user;

    @BeforeEach
    void logIn() throws Exception {
        admin = token("admin", "12345");
        user = token("user1", "12345");
    }

    // --- Money ---

    @Test
    void transferMovesTheMoneyAndRecordsBothSides() throws Exception {
        String from = currentAccount("100", "0");
        String to = currentAccount("0", "0");

        assertThat(transfer(from, to, "40.10").getStatusCode().value()).isEqualTo(200);

        assertThat(balance(from)).isEqualTo(59.90);
        assertThat(balance(to)).isEqualTo(40.10);
        assertThat(operations(from)).hasSize(1);
        assertThat(operations(to)).hasSize(1);
        assertThat(operations(from).get(0).path("description").asText()).isEqualTo("Virement vers Amina Test");
        assertThat(operations(to).get(0).path("description").asText()).isEqualTo("Virement de Amina Test");
    }

    @Test
    void tooLongDescriptionsAreRefused() throws Exception {
        String account = currentAccount("100", "0");

        ResponseEntity<String> response = post("/accounts/credit",
                "{\"accountId\":\"" + account + "\",\"amount\":5,\"description\":\"" + "x".repeat(256) + "\"}");

        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(balance(account)).isEqualTo(100);
    }

    @Test
    void transferToAnUnknownAccountTakesNothingFromTheSource() throws Exception {
        String from = currentAccount("100", "0");

        assertThat(transfer(from, "does-not-exist", "40").getStatusCode().value()).isEqualTo(404);

        assertThat(balance(from)).isEqualTo(100);
        assertThat(operations(from)).isEmpty();
    }

    @Test
    void negativeZeroOrMissingAmountsAreRefused() throws Exception {
        String from = currentAccount("100", "0");
        String to = currentAccount("100", "0");

        for (String amount : List.of("-50", "0", "null", "1.005")) {
            assertThat(transfer(from, to, amount).getStatusCode().value()).as("transfer " + amount).isEqualTo(400);
            assertThat(move("debit", from, amount).getStatusCode().value()).as("debit " + amount).isEqualTo(400);
            assertThat(move("credit", from, amount).getStatusCode().value()).as("credit " + amount).isEqualTo(400);
        }

        assertThat(balance(from)).isEqualTo(100);
        assertThat(balance(to)).isEqualTo(100);
    }

    @Test
    void transferToTheSameAccountIsRefused() throws Exception {
        String account = currentAccount("100", "0");

        assertThat(transfer(account, account, "10").getStatusCode().value()).isEqualTo(400);
        assertThat(operations(account)).isEmpty();
    }

    @Test
    void centsAddUpExactly() throws Exception {
        String account = currentAccount("0", "0");

        move("credit", account, "0.10");
        move("credit", account, "0.20");

        assertThat(move("debit", account, "0.30").getStatusCode().value()).isEqualTo(200);
        assertThat(balance(account)).isEqualTo(0);
    }

    @Test
    void overdraftIsTheLimitForCurrentAccountsAndSavingsHaveNone() throws Exception {
        String current = currentAccount("100", "50");
        assertThat(move("debit", current, "150").getStatusCode().value()).isEqualTo(200);
        assertThat(move("debit", current, "0.01").getStatusCode().value()).isEqualTo(400);

        String saving = id(post("/accounts/saving?initialBalance=100&interestRate=2.5&customerId=" + customer(), null));
        assertThat(move("debit", saving, "100.01").getStatusCode().value()).isEqualTo(400);
        assertThat(balance(saving)).isEqualTo(100);
    }

    @Test
    void simultaneousOperationsAreAllCounted() throws Exception {
        String account = currentAccount("0", "0");
        String other = currentAccount("1000", "0");
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Integer>> work = IntStream.range(0, 40).<Callable<Integer>>mapToObj(i -> () ->
                    (i % 2 == 0 ? transfer(other, account, "10") : move("credit", account, "10")).getStatusCode().value()
            ).toList();
            for (Future<Integer> result : pool.invokeAll(work)) {
                assertThat(result.get()).isEqualTo(200);
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(balance(account)).isEqualTo(400);
        assertThat(balance(other)).isEqualTo(800);
    }

    @Test
    void oppositeTransfersDoNotBlockEachOther() throws Exception {
        String a = currentAccount("1000", "0");
        String b = currentAccount("1000", "0");
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Integer>> work = IntStream.range(0, 40).<Callable<Integer>>mapToObj(i -> () ->
                    (i % 2 == 0 ? transfer(a, b, "10") : transfer(b, a, "10")).getStatusCode().value()
            ).toList();
            for (Future<Integer> result : pool.invokeAll(work)) {
                assertThat(result.get()).isEqualTo(200);
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(balance(a)).isEqualTo(1000);
        assertThat(balance(b)).isEqualTo(1000);
    }

    @Test
    void accountsCannotBeOpenedWithNegativeFigures() throws Exception {
        long customer = customer();

        assertThat(post("/accounts/current?initialBalance=-1&overDraft=0&customerId=" + customer, null).getStatusCode().value()).isEqualTo(400);
        assertThat(post("/accounts/current?initialBalance=0&overDraft=-1&customerId=" + customer, null).getStatusCode().value()).isEqualTo(400);
        assertThat(post("/accounts/saving?initialBalance=0&interestRate=-1&customerId=" + customer, null).getStatusCode().value()).isEqualTo(400);
    }

    @Test
    void historyOfAnUnknownAccountIsNotFound() {
        assertThat(get("/accounts/does-not-exist/operations", admin).getStatusCode().value()).isEqualTo(404);
    }

    // --- Customers ---

    @Test
    void customerWithAccountsCannotBeDeletedAndTheReasonIsGiven() throws Exception {
        long customer = customer();
        post("/accounts/current?initialBalance=10&overDraft=0&customerId=" + customer, null);

        ResponseEntity<String> response = call(HttpMethod.DELETE, "/customers/" + customer, null, admin);

        assertThat(response.getStatusCode().value()).isEqualTo(409);
        assertThat(json.readTree(response.getBody()).path("detail").asText()).isNotBlank();
        assertThat(get("/customers/" + customer, admin).getStatusCode().value()).isEqualTo(200);
    }

    @Test
    void customerWithoutAccountsCanBeDeleted() throws Exception {
        long customer = customer();

        assertThat(call(HttpMethod.DELETE, "/customers/" + customer, null, admin).getStatusCode().value()).isEqualTo(200);
        assertThat(get("/customers/" + customer, admin).getStatusCode().value()).isEqualTo(404);
    }

    @Test
    void customersNeedARealNameAndEmail() {
        assertThat(post("/customers", "{\"name\":\"\",\"email\":\"a@b.ma\"}").getStatusCode().value()).isEqualTo(400);
        assertThat(post("/customers", "{\"name\":\"Amina\",\"email\":\"nope\"}").getStatusCode().value()).isEqualTo(400);
        assertThat(post("/customers", "{}").getStatusCode().value()).isEqualTo(400);
    }

    @Test
    void searchIgnoresCase() throws Exception {
        post("/customers", "{\"name\":\"Zineb Searchable\",\"email\":\"z@b.ma\"}");

        assertThat(json.readTree(get("/customers/search?keyword=zineb search", user).getBody())).hasSize(1);
    }

    // --- Access ---

    @Test
    void wrongPasswordAndMissingTokenAreRefused() {
        assertThat(login("admin", "wrong").getStatusCode().value()).isEqualTo(401);
        assertThat(get("/customers", null).getStatusCode().value()).isEqualTo(401);
        assertThat(get("/accounts", "not-a-token").getStatusCode().value()).isEqualTo(401);
    }

    @Test
    void plainUserCanReadButNotChange() throws Exception {
        String account = currentAccount("100", "0");

        assertThat(get("/customers", user).getStatusCode().value()).isEqualTo(200);
        assertThat(get("/accounts/" + account, user).getStatusCode().value()).isEqualTo(200);
        assertThat(call(HttpMethod.POST, "/customers", "{\"name\":\"Amina\",\"email\":\"a@b.ma\"}", user).getStatusCode().value()).isEqualTo(403);
        assertThat(call(HttpMethod.POST, "/accounts/credit", "{\"accountId\":\"" + account + "\",\"amount\":5}", user).getStatusCode().value()).isEqualTo(403);
        assertThat(call(HttpMethod.DELETE, "/customers/1", null, user).getStatusCode().value()).isEqualTo(403);
    }

    @Test
    void swaggerAddressFromTheReadmeOpensWithoutLogin() {
        assertThat(get("/swagger-ui.html", null).getStatusCode().value()).isIn(200, 302);
        assertThat(get("/v3/api-docs", null).getBody()).contains("bearer");
    }

    @Test
    void onlyTheAngularAppMayCallFromABrowser() {
        assertThat(preflight("http://localhost:4200").getHeaders().getAccessControlAllowOrigin()).isEqualTo("http://localhost:4200");
        assertThat(preflight("http://evil.example").getHeaders().getAccessControlAllowOrigin()).isNull();
    }

    // --- Helpers ---

    private ResponseEntity<String> preflight(String origin) {
        HttpHeaders headers = new HttpHeaders();
        headers.setOrigin(origin);
        headers.setAccessControlRequestMethod(HttpMethod.GET);
        return http.exchange("/customers", HttpMethod.OPTIONS, new HttpEntity<>(headers), String.class);
    }

    private ResponseEntity<String> login(String username, String password) {
        LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("username", username);
        form.add("password", password);
        return http.postForEntity("/login", form, String.class);
    }

    private String token(String username, String password) throws Exception {
        return json.readTree(login(username, password).getBody()).path("access-token").asText();
    }

    private long customer() throws Exception {
        return json.readTree(post("/customers", "{\"name\":\"Amina Test\",\"email\":\"amina@example.com\"}").getBody()).path("id").asLong();
    }

    private String currentAccount(String balance, String overDraft) throws Exception {
        return id(post("/accounts/current?initialBalance=" + balance + "&overDraft=" + overDraft + "&customerId=" + customer(), null));
    }

    private String id(ResponseEntity<String> response) throws Exception {
        return json.readTree(response.getBody()).path("id").asText();
    }

    private double balance(String account) throws Exception {
        return json.readTree(get("/accounts/" + account, admin).getBody()).path("balance").asDouble();
    }

    private JsonNode operations(String account) throws Exception {
        return json.readTree(get("/accounts/" + account + "/operations", admin).getBody());
    }

    private ResponseEntity<String> transfer(String from, String to, String amount) {
        return post("/accounts/transfer", "{\"accountSource\":\"" + from + "\",\"accountDestination\":\"" + to + "\",\"amount\":" + amount + "}");
    }

    private ResponseEntity<String> move(String kind, String account, String amount) {
        return post("/accounts/" + kind, "{\"accountId\":\"" + account + "\",\"amount\":" + amount + "}");
    }

    private ResponseEntity<String> get(String path, String token) {
        return call(HttpMethod.GET, path, null, token);
    }

    private ResponseEntity<String> post(String path, String body) {
        return call(HttpMethod.POST, path, body, admin);
    }

    private ResponseEntity<String> call(HttpMethod method, String path, String body, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return http.exchange(path, method, new HttpEntity<>(body, headers), String.class);
    }
}
