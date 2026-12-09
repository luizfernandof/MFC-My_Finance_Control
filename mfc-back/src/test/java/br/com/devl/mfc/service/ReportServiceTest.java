package br.com.devl.mfc.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import br.com.devl.mfc.auth.entity.User;
import br.com.devl.mfc.entity.Category;
import br.com.devl.mfc.entity.Transaction;
import br.com.devl.mfc.entity.TransactionGroup;
import br.com.devl.mfc.enums.TransactionGroupType;
import br.com.devl.mfc.enums.TransactionType;
import br.com.devl.mfc.exception.BusinessException;
import br.com.devl.mfc.repository.TransactionRepository;

@ExtendWith(MockitoExtension.class)
class ReportServiceTest {

	@Mock
	private TransactionRepository repository;

	@Test
	void generatesAReadablePdfForAnEmptyPeriod() throws Exception {
		User user = new User();
		when(repository.findByUserAndMonthAndYearOrderByDate(user, 8, 2026)).thenReturn(List.of());
		byte[] bytes = new ReportService(repository).generateMonthlyTransactionsPdf(user, 8, 2026);

		assertThat(bytes).startsWith(new byte[] { '%', 'P', 'D', 'F' });
		try (PDDocument document = Loader.loadPDF(bytes)) {
			assertThat(document.getNumberOfPages()).isEqualTo(1);
			assertThat(new PDFTextStripper().getText(document))
					.contains("MY FINANCE CONTROL", "EXTRATO MENSAL", "Relatório de Transações",
							"ENTRADAS", "SAÍDAS", "SALDO", "Nenhuma transação encontrada");
			assertThat(document.getDocumentInformation().getAuthor()).isEqualTo("My Finance Control");
		}
	}

	@Test
	void replacesUnsupportedGlyphsInsteadOfFailingTheWholeReport() throws Exception {
		User user = new User();
		Category category = new Category();
		category.setName("Alimentação");
		Transaction transaction = new Transaction();
		transaction.setDescription("Almoço 🥗");
		transaction.setAmount(new BigDecimal("42.50"));
		transaction.setDate(LocalDate.of(2026, 8, 20));
		transaction.setType(TransactionType.EXPENSE);
		transaction.setCategory(category);
		when(repository.findByUserAndMonthAndYearOrderByDate(user, 8, 2026)).thenReturn(List.of(transaction));

		byte[] bytes = new ReportService(repository).generateMonthlyTransactionsPdf(user, 8, 2026);

		try (PDDocument document = Loader.loadPDF(bytes)) {
			assertThat(new PDFTextStripper().getText(document))
					.contains("Almoço ?", "Alimentação", "TRANSAÇÕES DO MÊS", "1 lançamento");
		}
	}

	@Test
	void repeatsTheVisualHeaderAndTableOnContinuationPages() throws Exception {
		User user = new User();
		user.setEmail("teste@mfc.local");
		Category category = new Category();
		category.setName("Moradia");
		Transaction transaction = new Transaction();
		transaction.setDescription("Aluguel residencial");
		transaction.setAmount(new BigDecimal("1650.00"));
		transaction.setDate(LocalDate.of(2026, 8, 8));
		transaction.setType(TransactionType.EXPENSE);
		transaction.setCategory(category);
		when(repository.findByUserAndMonthAndYearOrderByDate(user, 8, 2026))
				.thenReturn(Collections.nCopies(30, transaction));

		byte[] bytes = new ReportService(repository).generateMonthlyTransactionsPdf(user, 8, 2026);

		try (PDDocument document = Loader.loadPDF(bytes)) {
			String text = new PDFTextStripper().getText(document);
			assertThat(document.getNumberOfPages()).isGreaterThan(1);
			assertThat(text).contains("Agosto de 2026 - continuação", "Página 2 de 2");
		}
	}

	@Test
	void generatesCategoryAnalysisWithSharesComparisonAndLargestExpense() throws Exception {
		User user = new User();
		user.setEmail("teste@mfc.local");
		Category housing = category("Moradia");
		Category food = category("Alimentação");
		List<Transaction> current = List.of(
				transaction("Aluguel residencial", "1650.00", LocalDate.of(2026, 7, 8), housing),
				transaction("Supermercado", "800.00", LocalDate.of(2026, 7, 11), food),
				transaction("Padaria", "20.00", LocalDate.of(2026, 7, 15), food));
		List<Transaction> previous = List.of(
				transaction("Aluguel residencial", "1500.00", LocalDate.of(2026, 6, 8), housing),
				transaction("Supermercado", "1000.00", LocalDate.of(2026, 6, 11), food));
		when(repository.findByUserAndMonthAndYearOrderByDate(user, 7, 2026)).thenReturn(current);
		when(repository.findByUserAndMonthAndYearOrderByDate(user, 6, 2026)).thenReturn(previous);

		byte[] bytes = new ReportService(repository).generateMonthlyCategoryAnalysisPdf(user, 7, 2026);

		try (PDDocument document = Loader.loadPDF(bytes)) {
			String text = new PDFTextStripper().getText(document);
			assertThat(document.getDocumentInformation().getTitle()).isEqualTo("Gastos por categoria - Julho de 2026");
			assertThat(text).contains("MY FINANCE CONTROL", "GASTOS POR CATEGORIA", "TOTAL GASTO",
					"RANKING COMPLETO", "Comparado com Junho de 2026", "Moradia", "Alimentação",
					"Maior: R$ 1.650,00", "Maior: R$ 800,00");
		}
	}

	@Test
	void paginatesTheCompleteCategoryRanking() throws Exception {
		User user = new User();
		user.setEmail("teste@mfc.local");
		List<Transaction> transactions = new ArrayList<>();
		for (int index = 1; index <= 18; index++) {
			transactions.add(transaction("Despesa " + index, String.valueOf(100 + index),
					LocalDate.of(2026, 7, Math.min(index, 28)), category("Categoria " + index)));
		}
		when(repository.findByUserAndMonthAndYearOrderByDate(user, 7, 2026)).thenReturn(transactions);
		when(repository.findByUserAndMonthAndYearOrderByDate(user, 6, 2026)).thenReturn(List.of());

		byte[] bytes = new ReportService(repository).generateMonthlyCategoryAnalysisPdf(user, 7, 2026);

		try (PDDocument document = Loader.loadPDF(bytes)) {
			String text = new PDFTextStripper().getText(document);
			assertThat(document.getNumberOfPages()).isGreaterThan(1);
			assertThat(text).contains("Julho de 2026 - continuação", "Categoria 18", "Página 2 de 2");
		}
	}

	@Test
	void comparesJanuaryWithDecemberFromThePreviousYear() throws Exception {
		User user = new User();
		user.setEmail("teste@mfc.local");
		when(repository.findByUserAndMonthAndYearOrderByDate(user, 1, 2026)).thenReturn(List.of());
		when(repository.findByUserAndMonthAndYearOrderByDate(user, 12, 2025)).thenReturn(List.of());

		byte[] bytes = new ReportService(repository).generateMonthlyCategoryAnalysisPdf(user, 1, 2026);

		try (PDDocument document = Loader.loadPDF(bytes)) {
			assertThat(new PDFTextStripper().getText(document))
					.contains("Janeiro de 2026", "Comparado com Dezembro de 2025", "Nenhuma despesa encontrada");
		}
	}

	@Test
	void generatesIncomeAnalysisWithSharesComparisonAndLargestIncome() throws Exception {
		User user = new User();
		user.setEmail("teste@mfc.local");
		Category salary = category("Salário");
		Category freelance = category("Freelance");
		List<Transaction> current = List.of(
				transaction("Salário mensal", "5000.00", LocalDate.of(2026, 7, 5), salary, TransactionType.INCOME),
				transaction("Projeto web", "1200.00", LocalDate.of(2026, 7, 15), freelance, TransactionType.INCOME));
		List<Transaction> previous = List.of(
				transaction("Salário mensal", "4000.00", LocalDate.of(2026, 6, 5), salary, TransactionType.INCOME));
		when(repository.findByUserAndMonthAndYearOrderByDate(user, 7, 2026)).thenReturn(current);
		when(repository.findByUserAndMonthAndYearOrderByDate(user, 6, 2026)).thenReturn(previous);

		byte[] bytes = new ReportService(repository).generateMonthlyIncomeAnalysisPdf(user, 7, 2026);

		try (PDDocument document = Loader.loadPDF(bytes)) {
			String text = new PDFTextStripper().getText(document);
			assertThat(document.getDocumentInformation().getTitle()).isEqualTo("Receitas por categoria - Julho de 2026");
			assertThat(text).contains("MY FINANCE CONTROL", "RECEITAS POR CATEGORIA", "TOTAL RECEBIDO",
					"RANKING COMPLETO", "Comparado com Junho de 2026", "Salário", "Freelance",
					"Maior: R$ 5.000,00", "+25,0%");
		}
	}

	@Test
	void generatesEmptyStateWhenNoIncomesExistInThePeriod() throws Exception {
		User user = new User();
		user.setEmail("teste@mfc.local");
		when(repository.findByUserAndMonthAndYearOrderByDate(user, 7, 2026)).thenReturn(List.of());
		when(repository.findByUserAndMonthAndYearOrderByDate(user, 6, 2026)).thenReturn(List.of());

		byte[] bytes = new ReportService(repository).generateMonthlyIncomeAnalysisPdf(user, 7, 2026);

		try (PDDocument document = Loader.loadPDF(bytes)) {
			assertThat(new PDFTextStripper().getText(document))
					.contains("RECEITAS POR CATEGORIA", "Nenhuma receita encontrada");
		}
	}

	@Test
	void generatesCommitmentsReportWithProjectionAndActiveGroups() throws Exception {
		User user = new User();
		user.setEmail("teste@mfc.local");
		Category electronics = category("Eletrônicos");
		Category subscriptions = category("Assinaturas");
		Category salary = category("Salário");

		TransactionGroup installmentGroup = group(TransactionGroupType.INSTALLMENT, 4);
		TransactionGroup recurringExpenseGroup = group(TransactionGroupType.RECURRING, null);
		TransactionGroup recurringIncomeGroup = group(TransactionGroupType.RECURRING, null);

		Transaction pastInstallment = groupedTransaction("Notebook (1/4)", "500.00", LocalDate.of(2026, 11, 10),
				electronics, TransactionType.EXPENSE, installmentGroup);
		Transaction decInstallment = groupedTransaction("Notebook (2/4)", "500.00", LocalDate.of(2026, 12, 10),
				electronics, TransactionType.EXPENSE, installmentGroup);
		Transaction janInstallment = groupedTransaction("Notebook (3/4)", "500.00", LocalDate.of(2027, 1, 10),
				electronics, TransactionType.EXPENSE, installmentGroup);
		Transaction febInstallment = groupedTransaction("Notebook (4/4)", "500.00", LocalDate.of(2027, 2, 10),
				electronics, TransactionType.EXPENSE, installmentGroup);

		Transaction decSub = groupedTransaction("Streaming [Recorrente]", "50.00", LocalDate.of(2026, 12, 15),
				subscriptions, TransactionType.EXPENSE, recurringExpenseGroup);
		Transaction janSub = groupedTransaction("Streaming [Recorrente]", "50.00", LocalDate.of(2027, 1, 15),
				subscriptions, TransactionType.EXPENSE, recurringExpenseGroup);

		Transaction decSalary = groupedTransaction("Salário [Recorrente]", "5000.00", LocalDate.of(2026, 12, 5),
				salary, TransactionType.INCOME, recurringIncomeGroup);
		Transaction avulso = transaction("Presente", "200.00", LocalDate.of(2026, 12, 20), electronics,
				TransactionType.EXPENSE);

		List<Transaction> period = List.of(decSalary, decInstallment, decSub, avulso, janInstallment, janSub,
				febInstallment);
		List<Transaction> grouped = List.of(pastInstallment, decSalary, decInstallment, decSub, janInstallment, janSub,
				febInstallment);

		when(repository.findByUserAndDateBetweenWithDetailsOrderByDate(user, LocalDate.of(2026, 12, 1),
				LocalDate.of(2027, 5, 31))).thenReturn(period);
		when(repository.findGroupedByUserWithDetailsOrderByDate(user)).thenReturn(grouped);

		byte[] bytes = new ReportService(repository).generateCommitmentsPdf(user, 12, 2026, 6);

		try (PDDocument document = Loader.loadPDF(bytes)) {
			String text = new PDFTextStripper().getText(document);
			assertThat(document.getDocumentInformation().getTitle())
					.isEqualTo("Compromissos futuros - Dez/2026 a Mai/2027");
			assertThat(text).contains("COMPROMISSOS FUTUROS", "PROJEÇÃO MENSAL",
					"PARCELAMENTOS E RECORRÊNCIAS ATIVAS", "1 parcelado - 2 recorrentes",
					"Notebook", "Restam 3 de 4", "R$ 1.500,00", "Streaming", "Salário", "REC. ENT.");
		}
	}

	@Test
	void paginatesCommitmentsWhenHorizonAndGroupsExceedOnePage() throws Exception {
		User user = new User();
		user.setEmail("teste@mfc.local");
		Category cat = category("Serviços");
		List<Transaction> grouped = new ArrayList<>();
		for (int index = 1; index <= 14; index++) {
			TransactionGroup g = group(TransactionGroupType.INSTALLMENT, 3);
			grouped.add(groupedTransaction("Compra " + index + " (1/3)", "100.00", LocalDate.of(2026, 12, 5),
					cat, TransactionType.EXPENSE, g));
			grouped.add(groupedTransaction("Compra " + index + " (2/3)", "100.00", LocalDate.of(2027, 1, 5),
					cat, TransactionType.EXPENSE, g));
		}

		when(repository.findByUserAndDateBetweenWithDetailsOrderByDate(user, LocalDate.of(2026, 12, 1),
				LocalDate.of(2028, 11, 30))).thenReturn(grouped);
		when(repository.findGroupedByUserWithDetailsOrderByDate(user)).thenReturn(grouped);

		byte[] bytes = new ReportService(repository).generateCommitmentsPdf(user, 12, 2026, 24);

		try (PDDocument document = Loader.loadPDF(bytes)) {
			String text = new PDFTextStripper().getText(document);
			assertThat(document.getNumberOfPages()).isGreaterThan(1);
			assertThat(text).contains("continuação", "Compra 14");
		}
	}

	@Test
	void rejectsInvalidCommitmentsHorizon() {
		User user = new User();
		ReportService service = new ReportService(repository);

		org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.generateCommitmentsPdf(user, 12, 2026, 0))
				.isInstanceOf(BusinessException.class);
		org.assertj.core.api.Assertions.assertThatThrownBy(() -> service.generateCommitmentsPdf(user, 12, 2026, 25))
				.isInstanceOf(BusinessException.class);
	}

	@Test
	void generatesCommitmentsEmptyGroupsStateCleanly() throws Exception {
		User user = new User();
		user.setEmail("teste@mfc.local");
		when(repository.findByUserAndDateBetweenWithDetailsOrderByDate(user, LocalDate.of(2026, 12, 1),
				LocalDate.of(2027, 11, 30))).thenReturn(List.of());
		when(repository.findGroupedByUserWithDetailsOrderByDate(user)).thenReturn(List.of());

		byte[] bytes = new ReportService(repository).generateCommitmentsPdf(user, 12, 2026, 12);

		try (PDDocument document = Loader.loadPDF(bytes)) {
			assertThat(new PDFTextStripper().getText(document))
					.contains("COMPROMISSOS FUTUROS", "Nenhum compromisso recorrente ou parcelado");
		}
	}

	private static Category category(String name) {
		Category category = new Category();
		category.setName(name);
		return category;
	}

	private static TransactionGroup group(TransactionGroupType type, Integer totalInstallments) {
		TransactionGroup group = new TransactionGroup();
		group.setId(UUID.randomUUID());
		group.setType(type);
		group.setTotalInstallments(totalInstallments);
		return group;
	}

	private static Transaction transaction(String description, String amount, LocalDate date, Category category) {
		return transaction(description, amount, date, category, TransactionType.EXPENSE);
	}

	private static Transaction transaction(String description, String amount, LocalDate date, Category category,
			TransactionType type) {
		Transaction transaction = new Transaction();
		transaction.setDescription(description);
		transaction.setAmount(new BigDecimal(amount));
		transaction.setDate(date);
		transaction.setType(type);
		transaction.setCategory(category);
		return transaction;
	}

	private static Transaction groupedTransaction(String description, String amount, LocalDate date, Category category,
			TransactionType type, TransactionGroup group) {
		Transaction transaction = transaction(description, amount, date, category, type);
		transaction.setGroup(group);
		return transaction;
	}
}
