package com.snapbuy;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.snapbuy.modules.auth.dto.AuthDtos;
import com.snapbuy.modules.warehouse.entity.InventoryItem;
import com.snapbuy.modules.warehouse.mapper.InventoryRepository;
import com.snapbuy.modules.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import java.util.Map;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import javax.imageio.ImageIO;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:snapbuyimagetest;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "snapbuy.data-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "snapbuy.upload-dir=./target/test-upload-files",
        "snapbuy.admin.phone=13800000000",
        "snapbuy.admin.password=SnapBuy@123"
})
class ImageUploadTests {
    private static final byte[] PNG = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO6ShxQAAAAASUVORK5CYII=");
    @Autowired MockMvc mvc;
    @Autowired AuthService auth;
    @Autowired InventoryRepository inventory;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @Autowired ObjectMapper json;

    private MockHttpServletRequestBuilder privateImage(String id, String url) throws Exception {
        return post("/api/user/profile/images").contentType("application/json")
                .content(json.writeValueAsBytes(Map.of("id", id, "filename", url.substring(url.lastIndexOf('/') + 1))));
    }

    @Test
    void apiRequiresPostAndBodyParameters() throws Exception {
        mvc.perform(get("/api/products")).andExpect(status().isMethodNotAllowed());
        mvc.perform(post("/api/products/detail?id=1").contentType("application/json").content("{\"id\":1}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/products/detail").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/products/storefront").contentType("application/json").content("{\"page\":1}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.code").value(0));
    }

    @Test
    void adminCanUploadAndRetrieveImageButOrdinaryUserCannotUploadProductImage() throws Exception {
        String adminToken = auth.login(new AuthDtos.LoginRequest("13800000000", "SnapBuy@123"), "127.0.0.1").token();
        String url = json.readTree(mvc.perform(multipart("/api/admin/products/image")
                        .file(png()).header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.url").exists())
                .andReturn().getResponse().getContentAsString()).path("data").path("url").asText();

        assertThat(url).startsWith("/api/images/").endsWith(".png");
        mvc.perform(post("/api/images").contentType("application/json").content(json.writeValueAsBytes(Map.of("filename", url.substring(url.lastIndexOf('/') + 1))))).andExpect(status().isOk()).andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG));

        String userToken = register("13991111111").token();
        mvc.perform(multipart("/api/admin/products/image").file(png()).header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/dashboard").header("Authorization", "Bearer " + userToken))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/admin/products/create").header("Authorization", "Bearer " + userToken)
                        .contentType("application/json").content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void largeProductUploadsAreServedAsCachedSizedPreviews() throws Exception {
        String adminToken = auth.login(new AuthDtos.LoginRequest("13800000000", "SnapBuy@123"), "127.0.0.1").token();
        var suppliedImage = System.getProperty("snapbuy.image-test-file");
        byte[] original;
        int originalWidth;
        int originalHeight;
        if (suppliedImage != null && !suppliedImage.isBlank()) {
            original = java.nio.file.Files.readAllBytes(java.nio.file.Path.of(suppliedImage));
            BufferedImage input = ImageIO.read(new java.io.ByteArrayInputStream(original));
            assertThat(input).isNotNull();
            originalWidth = input.getWidth();
            originalHeight = input.getHeight();
            input.flush();
        } else {
            BufferedImage large = new BufferedImage(2400, 1600, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < large.getHeight(); y++) {
                for (int x = 0; x < large.getWidth(); x++) {
                    int red = (x * 73 + y * 17) & 255;
                    int green = (x * 29 + y * 61) & 255;
                    int blue = (x * 47 + y * 37) & 255;
                    large.setRGB(x, y, (red << 16) | (green << 8) | blue);
                }
            }
            originalWidth = large.getWidth();
            originalHeight = large.getHeight();
            ByteArrayOutputStream encoded = new ByteArrayOutputStream();
            ImageIO.write(large, "jpeg", encoded);
            original = encoded.toByteArray();
            large.flush();
        }
        assertThat(original).hasSizeGreaterThan(350_000);

        long start = System.nanoTime();
        String url = json.readTree(mvc.perform(multipart("/api/admin/products/image")
                        .file(new MockMultipartFile("file", "large.jpg", "image/jpeg", original))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString())
                .path("data").path("url").asText();
        String filename = url.substring(url.lastIndexOf('/') + 1);
        var response = mvc.perform(post("/api/images").contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of("filename", filename))))
                .andExpect(status().isOk()).andExpect(content().contentType("image/jpeg"))
                .andReturn().getResponse().getContentAsByteArray();

        assertThat(response.length).isLessThan(original.length);
        assertThat(response.length).isLessThan(original.length / 2);
        var cached = mvc.perform(post("/api/images").contentType("application/json")
                        .content(json.writeValueAsBytes(Map.of("filename", filename))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
        assertThat(cached).containsExactly(response);
        BufferedImage preview = ImageIO.read(new java.io.ByteArrayInputStream(response));
        assertThat(Math.max(preview.getWidth(), preview.getHeight())).isLessThanOrEqualTo(1600);
        preview.flush();
        System.out.printf("Image preview: %dx%d, %,d bytes -> %,d bytes; upload+preview %,d ms; cached response verified%n",
                originalWidth, originalHeight, original.length, response.length,
                (System.nanoTime() - start) / 1_000_000);
    }

    @Test
    void privateImagesFollowTheProfileAndCanBeReplacedByAdmin() throws Exception {
        var data = new AuthDtos.RegisterRequest("13993333333", "123456", "secret1", "资料用户", "SNAPADMIN",
                null, null, null, null, null, null, null);
        var profile = new MockMultipartFile("profile", "profile.json", "application/json", json.writeValueAsBytes(data));
        var result = mvc.perform(multipart("/api/auth/register").file(profile)
                .file(new MockMultipartFile("avatarUrl", "avatar.png", "image/png", PNG))
                .file(new MockMultipartFile("wechatCode", "wechat.png", "image/png", PNG))
                .file(new MockMultipartFile("alipayCode", "alipay.png", "image/png", PNG)))
                .andExpect(status().isOk()).andReturn().getResponse();
        var owner = json.readTree(result.getContentAsByteArray()).get("data");
        String id = owner.at("/user/id").asText();
        String token = "Bearer " + owner.get("token").asText();
        String admin = "Bearer " + auth.login(new AuthDtos.LoginRequest("13800000000", "SnapBuy@123"), "127.0.0.1").token();
        String other = "Bearer " + register("13994444444").token();
        for (String field : new String[]{"avatarUrl", "wechatCode", "alipayCode"}) {
            String url = owner.get("user").get(field).asText();
            assertThat(url).startsWith("/api/user/profile/images/" + id + "/");
            mvc.perform(privateImage(id, url).header("Authorization", token)).andExpect(content().bytes(PNG));
            mvc.perform(privateImage(id, url).header("Authorization", admin)).andExpect(content().bytes(PNG));
            mvc.perform(privateImage(id, url).header("Authorization", other)).andExpect(status().isForbidden());
            mvc.perform(privateImage(id, url)).andExpect(status().is4xxClientError());
        }
        String original = owner.at("/user/avatarUrl").asText();
        var update = new MockMultipartFile("profile", "profile.json", "application/json", json.writeValueAsBytes(owner.get("user")));
        mvc.perform(multipart("/api/user/profile/update").file(update)
                .file(new MockMultipartFile("avatarUrl", "bad.png", "image/png", new byte[]{1,2}))
                .header("Authorization", token)).andExpect(status().isBadRequest());
        mvc.perform(privateImage(id, original).header("Authorization", token)).andExpect(content().bytes(PNG));
        var edit = new MockMultipartFile("profile", "profile.json", "application/json",
                json.writeValueAsBytes(Map.of("id", id, "data", owner.get("user"))));
        mvc.perform(multipart("/api/admin/users/update").file(edit)
                .file(new MockMultipartFile("avatarUrl", "replacement.png", "image/png", PNG))
                .header("Authorization", admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.wechatCode").value(owner.at("/user/wechatCode").asText()));
        mvc.perform(privateImage(id, original).header("Authorization", token)).andExpect(status().isNotFound());
    }

    @Test
    void ordinaryUsersCannotUploadImagesForInventoryListings() throws Exception {
        var owner = register("13992222222");
        InventoryItem item = new InventoryItem();
        item.setOrderId(InventoryFixture.order(jdbc, owner.user().id()));
        item.setSourceType(com.snapbuy.core.Codes.Origin.FLASH_SALE);
        item.setOwnerId(owner.user().id()); item.setProductName("测试商品"); item.setPurchasePrice(new BigDecimal("100"));
        item = inventory.save(item);
        String image = inventory.findById(item.getId()).orElseThrow().getImageUrl();

        mvc.perform(multipart("/api/user/inventory/" + item.getId() + "/image").file(png())
                        .header("Authorization", "Bearer " + owner.token()))
                .andExpect(status().isNotFound());
        mvc.perform(post("/api/user/inventory/" + item.getId() + "/list")
                        .header("Authorization", "Bearer " + owner.token())
                        .contentType("application/json").content("{\"price\":120,\"rewardType\":\"POINTS\"}"))
                .andExpect(status().isNotFound());
        assertThat(inventory.findById(item.getId()).orElseThrow().getImageUrl()).isEqualTo(image);
    }

    @Test
    void nonImagesAndFilesAboveTenMegabytesAreRejected() throws Exception {
        String adminToken = auth.login(new AuthDtos.LoginRequest("13800000000", "SnapBuy@123"), "127.0.0.1").token();
        mvc.perform(multipart("/api/admin/products/image")
                        .file(new MockMultipartFile("file", "fake.png", "image/png", "<html>not an image</html>".getBytes()))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        byte[] tooLarge = new byte[10 * 1024 * 1024 + 1];
        System.arraycopy(PNG, 0, tooLarge, 0, PNG.length);
        mvc.perform(multipart("/api/admin/products/image")
                        .file(new MockMultipartFile("file", "large.png", "image/png", tooLarge))
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isPayloadTooLarge());
    }

    private AuthDtos.AuthResult register(String phone) {
        return auth.register(new AuthDtos.RegisterRequest(phone, "123456", "secret1", "图片用户", "SNAPADMIN",
                null, null, null, null, null, null, null));
    }

    private MockMultipartFile png() { return new MockMultipartFile("file", "picture.png", "image/png", PNG); }
}
