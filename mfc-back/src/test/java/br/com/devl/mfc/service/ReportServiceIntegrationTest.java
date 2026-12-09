package br.com.devl.mfc.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import br.com.devl.mfc.auth.entity.User;
import br.com.devl.mfc.auth.enums.UserRole;
import br.com.devl.mfc.auth.repository.UserRepository;
import br.com.devl.mfc.entity.Category;
import br.com.devl.mfc.entity.Transaction;
import br.com.devl.mfc.entity.TransactionGroup;
import br.com.devl.mfc.enums.CategoryType;
import br.com.devl.mfc.enums.TransactionGroupType;
import br.com.devl.mfc.enums.TransactionType;
import br.com.devl.mfc.repository.CategoryRepository;
import br.com.devl.mfc.repository.TransactionGroupRepository;
import br.com.devl.mfc.repository.TransactionRepository;

@SpringBootTest
@ActiveProfiles("test")
class ReportServiceIntegrationTest {

	@Autowired
	private ReportService reportService;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private CategoryRepository categoryRepository;

	@Autowired
	private TransactionRepository transactionRepository;

	@Autowired
	private TransactionGroupRepository transactionGroupRepository;

	@Test
	void generatesReportWithLazyCategoriesWhenOpenInViewIsDisabled() throws Exception {
		User user = new User();
		user.setEmail("report-" + UUID.randomUUID() + "@mfc.local");
		user.setPassword("encoded-password");
		user.setRole(UserRole.USER);
		user.setEnabled(true);
		user = userRepository.save(user);

		String categoryName = "Moradia Teste";
		Category category = new Category();
		category.setName(categoryName);
		category.setType(CategoryType.EXPENSE);
		category.setUser(user);
		category = categoryRepository.save(category);

		Category incomeCategory = new Category();
		incomeCategory.setName("Salário Teste");
		incomeCategory.setType(CategoryType.INCOME);
		incomeCategory.setUser(user);
		incomeCategory = categoryRepository.save(incomeCategory);

		TransactionGroup group = new TransactionGroup();
		group.setUser(user);
		group.setType(TransactionGroupType.INSTALLMENT);
		group.setTotalInstallments(2);
		group = transactionGroupRepository.save(group);

		Transaction transaction = new Transaction();
		transaction.setDescription("Aluguel residencial");
		transaction.setAmount(new BigDecimal("1650.00"));
		transaction.setDate(LocalDate.of(2026, 7, 8));
		transaction.setType(TransactionType.EXPENSE);
		transaction.setCategory(category);
		transaction.setUser(user);
		transactionRepository.save(transaction);

		Transaction income = new Transaction();
		income.setDescription("Salário julho");
		income.setAmount(new BigDecimal("4500.00"));
		income.setDate(LocalDate.of(2026, 7, 5));
		income.setType(TransactionType.INCOME);
		income.setCategory(incomeCategory);
		income.setUser(user);
		transactionRepository.save(income);

		Transaction installment1 = new Transaction();
		installment1.setDescription("Curso (1/2)");
		installment1.setAmount(new BigDecimal("250.00"));
		installment1.setDate(LocalDate.of(2026, 7, 15));
		installment1.setType(TransactionType.EXPENSE);
		installment1.setCategory(category);
		installment1.setGroup(group);
		installment1.setUser(user);
		transactionRepository.save(installment1);

		Transaction installment2 = new Transaction();
		installment2.setDescription("Curso (2/2)");
		installment2.setAmount(new BigDecimal("250.00"));
		installment2.setDate(LocalDate.of(2026, 8, 15));
		installment2.setType(TransactionType.EXPENSE);
		installment2.setCategory(category);
		installment2.setGroup(group);
		installment2.setUser(user);
		transactionRepository.save(installment2);

		byte[] bytes = reportService.generateMonthlyTransactionsPdf(user, 7, 2026);
		byte[] categoryBytes = reportService.generateMonthlyCategoryAnalysisPdf(user, 7, 2026);
		byte[] incomeBytes = reportService.generateMonthlyIncomeAnalysisPdf(user, 7, 2026);
		byte[] commitmentsBytes = reportService.generateCommitmentsPdf(user, 7, 2026, 6);

		assertThat(bytes).startsWith(new byte[] { '%', 'P', 'D', 'F' });
		try (PDDocument document = Loader.loadPDF(bytes)) {
			assertThat(new PDFTextStripper().getText(document))
					.contains("MY FINANCE CONTROL", "EXTRATO MENSAL", "Relatório de Transações",
							"Aluguel residencial", categoryName);
		}
		assertThat(categoryBytes).startsWith(new byte[] { '%', 'P', 'D', 'F' });
		try (PDDocument document = Loader.loadPDF(categoryBytes)) {
			assertThat(new PDFTextStripper().getText(document))
					.contains("MY FINANCE CONTROL", "GASTOS POR CATEGORIA", "Aluguel residencial", categoryName);
		}
		assertThat(incomeBytes).startsWith(new byte[] { '%', 'P', 'D', 'F' });
		try (PDDocument document = Loader.loadPDF(incomeBytes)) {
			assertThat(new PDFTextStripper().getText(document))
					.contains("MY FINANCE CONTROL", "RECEITAS POR CATEGORIA", "Salário julho", "Salário Teste");
		}
		assertThat(commitmentsBytes).startsWith(new byte[] { '%', 'P', 'D', 'F' });
		try (PDDocument document = Loader.loadPDF(commitmentsBytes)) {
			assertThat(new PDFTextStripper().getText(document))
					.contains("MY FINANCE CONTROL", "COMPROMISSOS FUTUROS", "Curso", "Restam 2 de 2");
		}
	}
}
