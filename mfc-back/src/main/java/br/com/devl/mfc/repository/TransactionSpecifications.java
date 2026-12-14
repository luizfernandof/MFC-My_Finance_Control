package br.com.devl.mfc.repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

import br.com.devl.mfc.auth.entity.User;
import br.com.devl.mfc.dto.TransactionFilterDTO;
import br.com.devl.mfc.entity.Transaction;
import br.com.devl.mfc.enums.TransactionGroupFilter;
import br.com.devl.mfc.enums.TransactionGroupType;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

public final class TransactionSpecifications {

	private TransactionSpecifications() {
	}

	public static Specification<Transaction> withFilters(User user, TransactionFilterDTO filter) {
		return (root, query, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			predicates.add(cb.equal(root.get("user"), user));

			if (filter.month() != null && filter.year() != null) {
				YearMonth period = YearMonth.of(filter.year(), filter.month());
				predicates.add(cb.between(root.get("date"), period.atDay(1), period.atEndOfMonth()));
			}

			if (filter.startDate() != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("date"), filter.startDate()));
			}
			if (filter.endDate() != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("date"), filter.endDate()));
			}

			if (filter.search() != null && !filter.search().isBlank()) {
				String term = "%" + filter.search().trim().toLowerCase() + "%";
				predicates.add(cb.or(
						cb.like(cb.lower(root.get("description")), term),
						cb.like(cb.lower(root.get("category").get("name")), term)));
			}

			if (filter.type() != null) {
				predicates.add(cb.equal(root.get("type"), filter.type()));
			}

			if (filter.categoryId() != null) {
				predicates.add(cb.equal(root.get("category").get("id"), filter.categoryId()));
			}

			if (filter.minAmount() != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("amount"), filter.minAmount()));
			}
			if (filter.maxAmount() != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("amount"), filter.maxAmount()));
			}

			if (filter.group() != null) {
				Join<Object, Object> group = root.join("group", JoinType.LEFT);
				predicates.add(filter.group() == TransactionGroupFilter.NONE
						? group.isNull()
						: cb.equal(group.get("type"), TransactionGroupType.valueOf(filter.group().name())));
			}

			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}
}
