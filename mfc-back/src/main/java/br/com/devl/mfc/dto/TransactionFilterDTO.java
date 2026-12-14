package br.com.devl.mfc.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import br.com.devl.mfc.enums.TransactionGroupFilter;
import br.com.devl.mfc.enums.TransactionType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;

public record TransactionFilterDTO(
		    @Min(value = 1, message = "O mês deve estar entre 1 e 12")
		    @Max(value = 12, message = "O mês deve estar entre 1 e 12")
		    Integer month,
		    @Min(value = 2000, message = "O ano deve estar entre 2000 e 2200")
		    @Max(value = 2200, message = "O ano deve estar entre 2000 e 2200")
		    Integer year,
		    @Size(max = 100, message = "A busca deve ter no máximo 100 caracteres")
		    String search,
		    TransactionType type,
		    @Positive(message = "A categoria é inválida")
		    Long categoryId,
		    @DecimalMin(value = "0.01", message = "O valor mínimo deve ser maior que zero")
		    @Digits(integer = 13, fraction = 2, message = "O valor deve ter no máximo 13 inteiros e 2 decimais")
		    BigDecimal minAmount,
		    @DecimalMin(value = "0.01", message = "O valor máximo deve ser maior que zero")
		    @Digits(integer = 13, fraction = 2, message = "O valor deve ter no máximo 13 inteiros e 2 decimais")
		    BigDecimal maxAmount,
		    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
		    LocalDate startDate,
		    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
		    LocalDate endDate,
		    TransactionGroupFilter group
		) {}
