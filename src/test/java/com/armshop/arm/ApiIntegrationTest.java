package com.armshop.arm;

import com.armshop.arm.model.Category;
import com.armshop.arm.model.Product;
import com.armshop.arm.model.User;
import com.armshop.arm.repository.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class ApiIntegrationTest {

    private static final String PASSWORD = "password123";

    @Autowired private WebApplicationContext context;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private CartRepository cartRepository;
    @Autowired private CartItemRepository cartItemRepository;
    @Autowired private WishlistRepository wishlistRepository;
    @Autowired private WishlistItemRepository wishlistItemRepository;
    @Autowired private ReviewRepository reviewRepository;
    @Autowired private OrderRepository orderRepository;
    @Autowired private OrderItemRepository orderItemRepository;
    @Autowired private OrderStatusHistoryRepository historyRepository;
    @Autowired private CouponRepository couponRepository;

    private MockMvc mockMvc;

    private User admin;
    private User staff;
    private User alice;
    private User bob;
    private Product watch;
    private Product hiddenWatch;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();

        admin = createUser("admin@arm.test", "Admin", User.Role.ADMIN);
        staff = createUser("staff@arm.test", "Staff", User.Role.STAFF);
        alice = createUser("alice@arm.test", "Alice", User.Role.CUSTOMER);
        bob = createUser("bob@arm.test", "Bob", User.Role.CUSTOMER);

        Category category = new Category();
        category.setName("Men");
        category = categoryRepository.save(category);

        watch = createProduct("Casio Classic", "150.00", 10, true, category);
        hiddenWatch = createProduct("Prototype", "99.00", 5, false, category);
    }

    @AfterEach
    void cleanUp() {
        historyRepository.deleteAll();
        orderItemRepository.deleteAll();
        orderRepository.deleteAll();
        cartItemRepository.deleteAll();
        cartRepository.deleteAll();
        wishlistItemRepository.deleteAll();
        wishlistRepository.deleteAll();
        reviewRepository.deleteAll();
        couponRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        userRepository.deleteAll();
    }

    private User createUser(String email, String name, User.Role role) {
        User user = new User();
        user.setEmail(email);
        user.setFullName(name);
        user.setPassword(passwordEncoder.encode(PASSWORD));
        user.setRole(role);
        return userRepository.save(user);
    }

    private Product createProduct(String name, String price, int stock, boolean active, Category category) {
        Product product = new Product();
        product.setName(name);
        product.setPrice(new BigDecimal(price));
        product.setStockQuantity(stock);
        product.setActive(active);
        product.setCategory(category);
        return productRepository.save(product);
    }

    private MockHttpSession login(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private static long extractId(String json, String field) {
        Matcher matcher = Pattern.compile("\"" + field + "\":(\\d+)").matcher(json);
        assertTrue(matcher.find(), "field " + field + " not found in " + json);
        return Long.parseLong(matcher.group(1));
    }

    @Test
    void registrationCannotOverwriteAnExistingAccountOrChooseARole() throws Exception {
        String body = "{\"id\":" + admin.getId() + ",\"role\":\"ADMIN\","
                + "\"fullName\":\"Attacker\",\"email\":\"attacker@arm.test\","
                + "\"password\":\"" + PASSWORD + "\"}";

        String response = mockMvc.perform(post("/api/users/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        assertNotEquals(admin.getId(), extractId(response, "id"));

        User adminAfter = userRepository.findById(admin.getId()).orElseThrow();
        assertEquals("admin@arm.test", adminAfter.getEmail());
        assertEquals(User.Role.ADMIN, adminAfter.getRole());
    }

    @Test
    void wrongPasswordReturns401() throws Exception {
        mockMvc.perform(post("/api/users/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@arm.test\",\"password\":\"wrong-password\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    @Test
    void loginChangesThePreviousSessionId() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String before = session.getId();

        MvcResult result = mockMvc.perform(post("/api/users/login")
                        .session(session)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@arm.test\",\"password\":\"" + PASSWORD + "\"}"))
                .andExpect(status().isOk())
                .andReturn();

        assertNotEquals(before, result.getRequest().getSession(false).getId());
    }

    @Test
    void anonymousRequestsToProtectedEndpointsGet401Json() throws Exception {
        mockMvc.perform(get("/api/orders"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.path").value("/api/orders"));
    }

    @Test
    void customerCannotAccessAnotherCustomersData() throws Exception {
        MockHttpSession aliceSession = login("alice@arm.test");

        mockMvc.perform(get("/api/cart/" + bob.getId()).session(aliceSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users/" + bob.getId()).session(aliceSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/users").session(aliceSession))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/dashboard/admin").session(aliceSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void roleChangeTakesEffectWithoutLoggingOut() throws Exception {
        MockHttpSession staffSession = login("staff@arm.test");
        mockMvc.perform(get("/api/orders").session(staffSession))
                .andExpect(status().isOk());

        MockHttpSession adminSession = login("admin@arm.test");
        mockMvc.perform(patch("/api/users/" + staff.getId() + "/role")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"CUSTOMER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("CUSTOMER"));

        mockMvc.perform(get("/api/orders").session(staffSession))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotChangeOwnRole() throws Exception {
        MockHttpSession adminSession = login("admin@arm.test");

        mockMvc.perform(patch("/api/users/" + admin.getId() + "/role")
                        .session(adminSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"role\":\"CUSTOMER\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void inactiveProductsAreHiddenFromCustomersButVisibleToStaff() throws Exception {
        mockMvc.perform(get("/api/products/" + hiddenWatch.getId()))
                .andExpect(status().isNotFound());

        mockMvc.perform(get("/api/products/page").param("size", "50"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].name").value("Casio Classic"));

        MockHttpSession staffSession = login("staff@arm.test");
        mockMvc.perform(get("/api/products/" + hiddenWatch.getId()).session(staffSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));
    }

    @Test
    void invalidProductReturnsFieldErrors() throws Exception {
        MockHttpSession staffSession = login("staff@arm.test");

        mockMvc.perform(post("/api/products")
                        .session(staffSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\",\"price\":-5,\"stockQuantity\":-1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages.name").exists())
                .andExpect(jsonPath("$.messages.price").exists())
                .andExpect(jsonPath("$.messages.stockQuantity").exists());
    }

    @Test
    void customersCannotCreateProducts() throws Exception {
        MockHttpSession aliceSession = login("alice@arm.test");

        mockMvc.perform(post("/api/products")
                        .session(aliceSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"price\":5,\"stockQuantity\":1,\"categoryId\":1}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void bulkStatusRequiresExplicitActiveValue() throws Exception {
        MockHttpSession staffSession = login("staff@arm.test");

        mockMvc.perform(put("/api/products/bulk/status")
                        .session(staffSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"productIds\":[" + watch.getId() + "]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.messages.active").exists());

        assertTrue(productRepository.findById(watch.getId()).orElseThrow().isActive());
    }

    @Test
    void fullCheckoutAndCancellationWorkflow() throws Exception {
        MockHttpSession aliceSession = login("alice@arm.test");
        long aliceId = alice.getId();

        mockMvc.perform(post("/api/cart/" + aliceId + "/add")
                        .session(aliceSession)
                        .param("productId", watch.getId().toString())
                        .param("quantity", "2"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/cart/" + aliceId).session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].product.name").value("Casio Classic"))
                .andExpect(jsonPath("$[0].quantity").value(2));

        mockMvc.perform(post("/api/orders/" + aliceId + "/quote")
                        .session(aliceSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingZone\":\"KHAN_YUNIS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subtotal").value(300.00))
                .andExpect(jsonPath("$.shippingFee").value(0.00))
                .andExpect(jsonPath("$.total").value(348.00));

        String orderJson = mockMvc.perform(post("/api/orders/" + aliceId)
                        .session(aliceSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingAddress\":\"Gaza, Al-Rimal\",\"phone\":\"0590000000\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalAmount").value(348.00))
                .andExpect(jsonPath("$.invoiceNumber", startsWith("INV-")))
                .andReturn().getResponse().getContentAsString();

        long orderId = extractId(orderJson, "id");
        assertEquals(8, productRepository.findById(watch.getId()).orElseThrow().getStockQuantity());

        mockMvc.perform(get("/api/cart/" + aliceId).session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        mockMvc.perform(get("/api/orders/" + orderId).session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("Alice"))
                .andExpect(jsonPath("$.items[0].productName").value("Casio Classic"));
        mockMvc.perform(get("/api/orders/user/" + aliceId).session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mockMvc.perform(get("/api/orders/" + orderId + "/history").session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].newStatus").value("PENDING"));
        mockMvc.perform(get("/api/orders/" + orderId + "/invoice").session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(348.00))
                .andExpect(jsonPath("$.lines", hasSize(1)));

        mockMvc.perform(get("/api/orders/" + orderId).session(login("bob@arm.test")))
                .andExpect(status().isForbidden());
        MockHttpSession staffSession = login("staff@arm.test");
        mockMvc.perform(get("/api/orders/" + orderId + "/items").session(staffSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/orders/page").session(staffSession).param("keyword", "alice"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));

        mockMvc.perform(post("/api/orders/" + orderId + "/cancel").session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        assertEquals(10, productRepository.findById(watch.getId()).orElseThrow().getStockQuantity());

        mockMvc.perform(post("/api/orders/" + orderId + "/cancel").session(aliceSession))
                .andExpect(status().isConflict());
        mockMvc.perform(put("/api/orders/" + orderId + "/status")
                        .session(staffSession)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CANCELLED\"}"))
                .andExpect(status().isOk());
        assertEquals(10, productRepository.findById(watch.getId()).orElseThrow().getStockQuantity());

        mockMvc.perform(get("/api/dashboard/admin").session(staffSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ordersByStatus.CANCELLED").value(1))
                .andExpect(jsonPath("$.salesByDay", hasSize(30)));
    }

    @Test
    void checkoutWithMoreThanStockIsRejected() throws Exception {
        MockHttpSession aliceSession = login("alice@arm.test");

        mockMvc.perform(post("/api/cart/" + alice.getId() + "/add")
                        .session(aliceSession)
                        .param("productId", watch.getId().toString())
                        .param("quantity", "11"))
                .andExpect(status().isConflict());
    }

    @Test
    void reviewsArePublicAndDoNotExposeEmails() throws Exception {
        MockHttpSession aliceSession = login("alice@arm.test");

        mockMvc.perform(post("/api/reviews")
                        .session(aliceSession)
                        .param("userId", alice.getId().toString())
                        .param("productId", watch.getId().toString())
                        .param("rating", "5")
                        .param("comment", "Great watch"))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/reviews/product/" + watch.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].reviewerName").value("Alice"))
                .andExpect(jsonPath("$[0].reviewerEmail").doesNotExist())
                .andExpect(content().string(not(containsString("alice@arm.test"))));

        mockMvc.perform(get("/api/reviews/product/" + watch.getId() + "/summary"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reviewCount").value(1))
                .andExpect(jsonPath("$.averageRating").value(5.0));
    }

    @Test
    void listingEndpointsWorkWithAndWithoutFilters() throws Exception {
        MockHttpSession adminSession = login("admin@arm.test");

        mockMvc.perform(get("/api/products/page"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/products/page")
                        .param("keyword", "50%_off")
                        .param("categoryId", "999")
                        .param("minPrice", "1")
                        .param("maxPrice", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/orders/page").session(adminSession))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/orders/page").session(adminSession)
                        .param("status", "PENDING")
                        .param("keyword", "alice")
                        .param("from", "2026-01-01")
                        .param("to", "2030-12-31"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/users/page").session(adminSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(4));
        mockMvc.perform(get("/api/users/page").session(adminSession)
                        .param("keyword", "ALI")
                        .param("role", "CUSTOMER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void wishlistReturnsProductDetails() throws Exception {
        MockHttpSession aliceSession = login("alice@arm.test");

        mockMvc.perform(post("/api/wishlist/" + alice.getId() + "/add/" + watch.getId())
                        .session(aliceSession))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/wishlist/" + alice.getId()).session(aliceSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].product.name").value("Casio Classic"));
    }
}
