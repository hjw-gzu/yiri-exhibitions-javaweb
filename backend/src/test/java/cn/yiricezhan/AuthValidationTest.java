package cn.yiricezhan;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import cn.yiricezhan.common.GlobalExceptionHandler;
import cn.yiricezhan.controller.AuthController;
import cn.yiricezhan.service.AuthService;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.*;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

class AuthValidationTest {
    AuthService service = mock(AuthService.class);
    MockMvc mvc;
    LocalValidatorFactoryBean validator;

    @BeforeEach
    void setup() {
        validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mvc =
                MockMvcBuilders.standaloneSetup(new AuthController(service))
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .setValidator(validator)
                        .setMessageConverters(
                                new MappingJackson2HttpMessageConverter(
                                        new ObjectMapper()
                                                .enable(
                                                        DeserializationFeature
                                                                .FAIL_ON_UNKNOWN_PROPERTIES)))
                        .build();
    }

    @AfterEach
    void close() {
        validator.close();
    }

    @Test
    void extraRoleCannotEscalateRegistration() throws Exception {
        mvc.perform(
                        post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"username\":\"testuser\",\"displayName\":\"测试\",\"password\":\"Password2026!\",\"role\":\"ADMIN\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        verifyNoInteractions(service);
    }

    @Test
    void over72Utf8BytesIsValidation400() throws Exception {
        String body =
                new ObjectMapper()
                        .writeValueAsString(
                                java.util.Map.of(
                                        "username",
                                        "testuser",
                                        "displayName",
                                        "测试",
                                        "password",
                                        "汉".repeat(30)));
        mvc.perform(
                        post("/api/auth/register")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }
}
