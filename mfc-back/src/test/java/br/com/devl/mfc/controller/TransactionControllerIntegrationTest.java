package br.com.devl.mfc.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TransactionControllerIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	private String accessToken;
	private Long foodCategoryId;
	private Long salaryCategoryId;

	@BeforeEach
	void authenticateAndSeedData() throws Exception {
		String email = "controller-" + UUID.randomUUID() + "@mfc.local";
		String password = "password123";

		// With a context path MockMvc leaves the servlet path empty, so it is informed explicitly for the public routes.
		mockMvc.perform(apiPost("/api/auth/register").servletPath("/auth/register").contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
				.andExpect(status().isCreated());

		MvcResult login = mockMvc.perform(apiPost("/api/auth/login").servletPath("/auth/login")
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
				.andExpect(status().isOk()).andReturn();
		accessToken = "Bearer " + json(login).get("accessToken").asText();

		foodCategoryId = createCategory("Alimentação", "EXPENSE");
		salaryCategoryId = createCategory("Salário", "INCOME");

		createTransaction("Mercado barato", "40.00", "2026-01-05", foodCategoryId, "EXPENSE", 1, false);
		createTransaction("Mercado caro", "180.00", "2026-01-06", foodCategoryId, "EXPENSE", 1, false);
		createTransaction("Notebook", "300.00", "2026-01-10", foodCategoryId, "EXPENSE", 3, false);
		createTransaction("Academia", "100.00", "2026-01-12", foodCategoryId, "EXPENSE", 1, true);
		createTransaction("Salário", "5000.00", "2026-01-15", salaryCategoryId, "INCOME", 1, false);
	}

	@Test
	void listsTheMonthWithPagingAndSortingWhenNoFilterIsSent() throws Exception {
		mockMvc.perform(apiGet("/api/transactions").header("Authorization", accessToken)
				.param("month", "1").param("year", "2026").param("sort", "amount,asc"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.totalElements").value(5))
				.andExpect(jsonPath("$.content[0].description").value("Mercado barato"))
				.andExpect(jsonPath("$.content[3].description").value("Mercado caro"))
				.andExpect(jsonPath("$.content[4].description").value("Salário"));
	}

	@Test
	void appliesEveryOptionalFilterThroughTheQueryParameters() throws Exception {
		mockMvc.perform(apiGet("/api/transactions").header("Authorization", accessToken)
				.param("month", "1").param("year", "2026").param("search", "mercado").param("type", "EXPENSE")
				.param("categoryId", foodCategoryId.toString()).param("minAmount", "45.00")
				.param("maxAmount", "1000.00").param("group", "NONE").param("sort", "date,asc"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].description").value("Mercado caro"));

		mockMvc.perform(apiGet("/api/transactions").header("Authorization", accessToken)
				.param("month", "1").param("year", "2026").param("group", "RECURRING"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].groupType").value("RECURRING"));

		mockMvc.perform(apiGet("/api/transactions").header("Authorization", accessToken)
				.param("month", "1").param("year", "2026").param("group", "INSTALLMENT"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].description").value("Notebook (1/3)"));

		mockMvc.perform(apiGet("/api/transactions").header("Authorization", accessToken)
				.param("month", "1").param("year", "2026").param("type", "INCOME"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.totalElements").value(1))
				.andExpect(jsonPath("$.content[0].description").value("Salário"));
	}

	@Test
	void filtersByDateRangeWhenMonthAndYearAreOmitted() throws Exception {
		mockMvc.perform(apiGet("/api/transactions").header("Authorization", accessToken)
				.param("startDate", "2026-01-13").param("endDate", "2026-04-30").param("sort", "date,asc"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.totalElements").value(5))
				.andExpect(jsonPath("$.content[0].description").value("Salário"))
				.andExpect(jsonPath("$.content[1].description").value("Notebook (2/3)"))
				.andExpect(jsonPath("$.content[4].description").value("Academia [Recorrente]"));

		mockMvc.perform(apiGet("/api/transactions").header("Authorization", accessToken)
				.param("month", "2").param("year", "2026").param("sort", "date,asc"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.page.totalElements").value(2))
				.andExpect(jsonPath("$.content[0].description").value("Notebook (2/3)"));
	}

	@Test
	void rejectsInvalidFiltersWithProblemDetails() throws Exception {
		mockMvc.perform(apiGet("/api/transactions").header("Authorization", accessToken).param("month", "1"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_PERIOD"))
				.andExpect(jsonPath("$.detail").value("Informe o mês e o ano para filtrar o período."));

		mockMvc.perform(apiGet("/api/transactions").header("Authorization", accessToken)
				.param("startDate", "2026-02-10").param("endDate", "2026-01-10"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_PERIOD"));

		mockMvc.perform(apiGet("/api/transactions").header("Authorization", accessToken)
				.param("month", "1").param("year", "2026").param("minAmount", "50.00").param("maxAmount", "10.00"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_AMOUNT_RANGE"));

		mockMvc.perform(apiGet("/api/transactions").header("Authorization", accessToken)
				.param("month", "13").param("year", "2026"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
				.andExpect(jsonPath("$.fields.month").value("O mês deve estar entre 1 e 12"));

		mockMvc.perform(apiGet("/api/transactions").header("Authorization", accessToken)
				.param("month", "1").param("year", "2026").param("minAmount", "abc"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

		mockMvc.perform(apiGet("/api/transactions").header("Authorization", accessToken)
				.param("month", "1").param("year", "2026").param("type", "FOO"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
	}

	@Test
	void keepsTheListingScopedToTheAuthenticatedUser() throws Exception {
		mockMvc.perform(apiGet("/api/transactions").param("month", "1").param("year", "2026"))
				.andExpect(status().isUnauthorized());
	}

	// MockMvc does not apply the servlet context path on its own, so every request sets it explicitly.
	private MockHttpServletRequestBuilder apiGet(String path) {
		return get(path).contextPath("/api");
	}

	private MockHttpServletRequestBuilder apiPost(String path) {
		return post(path).contextPath("/api");
	}

	private Long createCategory(String name, String type) throws Exception {
		MvcResult result = mockMvc.perform(apiPost("/api/categories").header("Authorization", accessToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("name", name + " " + UUID.randomUUID(), "type", type))))
				.andExpect(status().isOk()).andReturn();
		return json(result).get("id").asLong();
	}

	private void createTransaction(String description, String amount, String date, Long categoryId, String type,
			int installments, boolean recurring) throws Exception {
		String body = """
				{"description":"%s","amount":%s,"date":"%s","type":"%s","categoryId":%d,"installments":%d,
				 "recurring":%s,"occurrences":%s}
				""".formatted(description, amount, date, type, categoryId, installments, recurring, recurring ? 3 : "null")
				.replace("\n", "").replace("\t", "");
		mockMvc.perform(apiPost("/api/transactions").header("Authorization", accessToken)
				.contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isOk());
	}

	private JsonNode json(MvcResult result) throws Exception {
		return objectMapper.readTree(result.getResponse().getContentAsString());
	}
}
