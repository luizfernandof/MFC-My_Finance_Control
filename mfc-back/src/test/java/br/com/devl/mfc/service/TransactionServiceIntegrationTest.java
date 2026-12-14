package br.com.devl.mfc.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import br.com.devl.mfc.auth.entity.User;
import br.com.devl.mfc.auth.enums.UserRole;
import br.com.devl.mfc.auth.repository.UserRepository;
import br.com.devl.mfc.dto.TransactionFilterDTO;
import br.com.devl.mfc.dto.TransactionRequestDTO;
import br.com.devl.mfc.dto.TransactionResponseDTO;
import br.com.devl.mfc.entity.Category;
import br.com.devl.mfc.entity.Transaction;
import br.com.devl.mfc.enums.CategoryType;
import br.com.devl.mfc.enums.TransactionGroupFilter;
import br.com.devl.mfc.enums.TransactionType;
import br.com.devl.mfc.repository.CategoryRepository;
import br.com.devl.mfc.repository.TransactionRepository;

@SpringBootTest
@ActiveProfiles("test")
class TransactionServiceIntegrationTest {

	@Autowired
	private TransactionService transactionService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private CategoryRepository categoryRepository;

	@Autowired
	private TransactionRepository transactionRepository;

	@Test
	void listsTransactionsWithTheirLazyCategoryAfterRepositoryReturns() {
		User user = new User();
		user.setEmail("integration-" + UUID.randomUUID() + "@mfc.local");
		user.setPassword("encoded-password");
		user.setRole(UserRole.USER);
		user.setEnabled(true);
		user = userRepository.save(user);

		Category category = new Category();
		category.setName("Moradia " + UUID.randomUUID());
		category.setType(CategoryType.EXPENSE);
		category.setUser(user);
		category = categoryRepository.save(category);

		Transaction transaction = new Transaction();
		transaction.setDescription("Aluguel");
		transaction.setAmount(new BigDecimal("1500.00"));
		transaction.setDate(LocalDate.of(2026, 1, 8));
		transaction.setType(TransactionType.EXPENSE);
		transaction.setCategory(category);
		transaction.setUser(user);
		transactionRepository.save(transaction);

		var page = transactionService.list(user, 1, 2026, "", PageRequest.of(0, 10));

		assertThat(page.getContent())
				.extracting(TransactionResponseDTO::categoryName)
				.containsExactly(category.getName());
	}

	@Test
	void searchesByDescriptionOrCategoryAndKeepsPaginationPeriodAndUserScope() {
		User user = saveUser("search-owner-");
		User otherUser = saveUser("search-other-");
		Category food = saveCategory(user, "Alimentação");
		Category housing = saveCategory(user, "Moradia");
		Category otherFood = saveCategory(otherUser, "Alimentação");

		saveTransaction(user, food, "Mercado semanal", LocalDate.of(2026, 1, 8));
		saveTransaction(user, food, "Mercado extra", LocalDate.of(2026, 1, 15));
		saveTransaction(user, housing, "Aluguel", LocalDate.of(2026, 1, 10));
		saveTransaction(user, food, "Mercado fevereiro", LocalDate.of(2026, 2, 3));
		saveTransaction(otherUser, otherFood, "Mercado de outro usuário", LocalDate.of(2026, 1, 5));

		var firstPage = transactionService.list(user, 1, 2026, "  MERCADO  ",
				PageRequest.of(0, 1, Sort.by("description").ascending()));
		var secondPage = transactionService.list(user, 1, 2026, "mercado",
				PageRequest.of(1, 1, Sort.by("description").ascending()));
		var categoryMatch = transactionService.list(user, 1, 2026, "mora",
				PageRequest.of(0, 10, Sort.by("description").ascending()));

		assertThat(firstPage.getTotalElements()).isEqualTo(2);
		assertThat(firstPage.getTotalPages()).isEqualTo(2);
		assertThat(firstPage.getContent()).extracting(TransactionResponseDTO::description)
				.containsExactly("Mercado extra");
		assertThat(secondPage.getContent()).extracting(TransactionResponseDTO::description)
				.containsExactly("Mercado semanal");
		assertThat(categoryMatch.getContent()).extracting(TransactionResponseDTO::description)
				.containsExactly("Aluguel");
	}

	@Test
	void filtersByTypeCategoryAmountAndGroupWithinTheMonth() {
		User user = saveUser("filter-owner-");
		User otherUser = saveUser("filter-other-");
		Category food = saveCategory(user, "Alimentação");
		Category housing = saveCategory(user, "Moradia");
		Category salary = saveIncomeCategory(user, "Salário");
		Category otherFood = saveCategory(otherUser, "Alimentação");

		saveTransaction(user, food, "Mercado barato", LocalDate.of(2026, 1, 2), "40.00");
		saveTransaction(user, food, "Mercado caro", LocalDate.of(2026, 1, 3), "180.00");
		saveTransaction(user, housing, "Aluguel", LocalDate.of(2026, 1, 4), "1500.00");
		saveTransaction(user, salary, "Salário", LocalDate.of(2026, 1, 5), "5000.00", TransactionType.INCOME);
		saveTransaction(user, food, "Mercado fevereiro", LocalDate.of(2026, 2, 3), "50.00");
		saveTransaction(otherUser, otherFood, "Mercado de outro usuário", LocalDate.of(2026, 1, 5), "50.00");
		saveTransaction(otherUser, otherFood, "Aluguel de outro usuário", LocalDate.of(2026, 1, 5), "50.00");

		assertThat(descriptionsOf(filter(user, 1, null, null, null, null, null, null, null, null)))
				.containsExactlyInAnyOrder("Mercado barato", "Mercado caro", "Aluguel", "Salário");
		assertThat(descriptionsOf(filter(user, 1, "EXPENSE", null, null, null, null, null, null, null)))
				.containsExactlyInAnyOrder("Mercado barato", "Mercado caro", "Aluguel");
		assertThat(descriptionsOf(filter(user, 1, null, food.getId(), null, null, null, null, null, null)))
				.containsExactlyInAnyOrder("Mercado barato", "Mercado caro");
		assertThat(descriptionsOf(filter(user, 1, null, otherFood.getId(), null, null, null, null, null, null))).isEmpty();
		assertThat(descriptionsOf(filter(user, 1, null, null, "45.00", "1000.00", null, null, null, null)))
				.containsExactly("Mercado caro");
		assertThat(descriptionsOf(filter(user, 1, "EXPENSE", food.getId(), "40.00", "100.00", "mercado", null, null, null)))
				.containsExactly("Mercado barato");
	}

	@Test
	void filtersByInstallmentRecurringAndUngroupedTransactions() {
		User user = saveUser("group-filter-owner-");
		Category food = saveCategory(user, "Alimentação");

		transactionService.create(new TransactionRequestDTO("Notebook", new BigDecimal("300.00"),
				LocalDate.of(2026, 1, 10), food.getId(), TransactionType.EXPENSE, 3, false, null), user);
		transactionService.create(new TransactionRequestDTO("Academia", new BigDecimal("100.00"),
				LocalDate.of(2026, 1, 12), food.getId(), TransactionType.EXPENSE, 1, true, 2), user);
		saveTransaction(user, food, "Mercado avulso", LocalDate.of(2026, 1, 14));

		assertThat(descriptionsOf(filter(user, 1, null, null, null, null, null, null, null, "INSTALLMENT")))
				.containsExactly("Notebook (1/3)");
		assertThat(descriptionsOf(filter(user, 1, null, null, null, null, null, null, null, "RECURRING")))
				.containsExactly("Academia [Recorrente]");
		assertThat(descriptionsOf(filter(user, 1, null, null, null, null, null, null, null, "NONE")))
				.containsExactly("Mercado avulso");
	}

	@Test
	void filtersByDateRangeInsteadOfASingleMonth() {
		User user = saveUser("range-filter-owner-");
		User otherUser = saveUser("range-filter-other-");
		Category food = saveCategory(user, "Alimentação");
		Category otherFood = saveCategory(otherUser, "Alimentação");

		saveTransaction(user, food, "Dezembro", LocalDate.of(2025, 12, 28));
		saveTransaction(user, food, "Janeiro", LocalDate.of(2026, 1, 15));
		saveTransaction(user, food, "Fevereiro", LocalDate.of(2026, 2, 10));
		saveTransaction(otherUser, otherFood, "Outro usuário", LocalDate.of(2026, 1, 20));

		assertThat(descriptionsOf(listBetween(user, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 28))))
				.containsExactlyInAnyOrder("Janeiro", "Fevereiro");
		assertThat(descriptionsOf(listBetween(user, LocalDate.of(2026, 2, 1), null))).containsExactly("Fevereiro");
		assertThat(descriptionsOf(listBetween(user, null, LocalDate.of(2025, 12, 31)))).containsExactly("Dezembro");
		assertThat(descriptionsOf(transactionService.list(user,
				new TransactionFilterDTO(1, 2026, null, null, null, null, null, LocalDate.of(2026, 1, 15), null, null),
				PageRequest.of(0, 10, Sort.by("date").ascending()))))
				.containsExactly("Janeiro");
	}

	private Page<TransactionResponseDTO> listBetween(User user, LocalDate startDate, LocalDate endDate) {
		return transactionService.list(user,
				new TransactionFilterDTO(null, null, null, null, null, null, null, startDate, endDate, null),
				PageRequest.of(0, 10, Sort.by("date").ascending()));
	}

	private Page<TransactionResponseDTO> filter(User user, Integer month, String type, Long categoryId, String minAmount,
			String maxAmount, String search, LocalDate startDate, LocalDate endDate, String group) {
		TransactionFilterDTO filter = new TransactionFilterDTO(month, month == null ? null : 2026, search,
				type == null ? null : TransactionType.valueOf(type), categoryId,
				minAmount == null ? null : new BigDecimal(minAmount),
				maxAmount == null ? null : new BigDecimal(maxAmount), startDate, endDate,
				group == null ? null : TransactionGroupFilter.valueOf(group));
		return transactionService.list(user, filter, PageRequest.of(0, 10, Sort.by("date").ascending()));
	}

	private List<String> descriptionsOf(Page<TransactionResponseDTO> page) {
		return page.getContent().stream().map(TransactionResponseDTO::description).toList();
	}

	private Category saveIncomeCategory(User user, String name) {
		Category category = new Category();
		category.setName(name);
		category.setType(CategoryType.INCOME);
		category.setUser(user);
		return categoryRepository.save(category);
	}

	private User saveUser(String prefix) {
		User user = new User();
		user.setEmail(prefix + UUID.randomUUID() + "@mfc.local");
		user.setPassword("encoded-password");
		user.setRole(UserRole.USER);
		user.setEnabled(true);
		return userRepository.save(user);
	}

	private Category saveCategory(User user, String name) {
		Category category = new Category();
		category.setName(name);
		category.setType(CategoryType.EXPENSE);
		category.setUser(user);
		return categoryRepository.save(category);
	}

	private void saveTransaction(User user, Category category, String description, LocalDate date) {
		saveTransaction(user, category, description, date, "100.00");
	}

	private void saveTransaction(User user, Category category, String description, LocalDate date, String amount) {
		saveTransaction(user, category, description, date, amount, TransactionType.EXPENSE);
	}

	private void saveTransaction(User user, Category category, String description, LocalDate date, String amount,
			TransactionType type) {
		Transaction transaction = new Transaction();
		transaction.setDescription(description);
		transaction.setAmount(new BigDecimal(amount));
		transaction.setDate(date);
		transaction.setType(type);
		transaction.setCategory(category);
		transaction.setUser(user);
		transactionRepository.save(transaction);
	}
}
