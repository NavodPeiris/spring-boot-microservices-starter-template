package com.petcare.admin;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
class AdminServiceTest {

  @Autowired private MockMvc mvc;

  @Test
  void onlyAuthenticatedServicesCanRegister() throws Exception {
    mvc.perform(registration()).andExpect(status().isUnauthorized());
    var pending =
        mvc.perform(registration().with(httpBasic("admin", "admin-local")))
            .andExpect(request().asyncStarted())
            .andReturn();
    mvc.perform(asyncDispatch(pending)).andExpect(status().isCreated());
  }

  private static MockHttpServletRequestBuilder registration() {
    return post("/instances")
        .contentType(MediaType.APPLICATION_JSON)
        .content(
            """
            {"name": "vets-service", "healthUrl": "http://localhost:1/actuator/health"}\
            """);
  }
}
