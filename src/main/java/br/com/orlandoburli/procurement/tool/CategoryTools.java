package br.com.orlandoburli.procurement.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.dao.CategoryDao;
import br.com.orlandoburli.procurement.dao.CoverageDao;
import br.com.orlandoburli.procurement.model.tool.AgencyPeriod;
import br.com.orlandoburli.procurement.model.tool.Categories;
import br.com.orlandoburli.procurement.model.tool.ToolError;
import br.com.orlandoburli.procurement.model.tool.ToolResult;

/** Groups an agency's contracts by category. */
@Component
@Profile("!worker")
public class CategoryTools implements ContractTool {

    private final CategoryDao categories;
    private final CoverageDao coverage;

    public CategoryTools(CategoryDao categories, CoverageDao coverage) {
        this.categories = categories;
        this.coverage = coverage;
    }

    @Tool(description = """
        Count and sum an agency's contracts of a period by category, such as services or
        goods. Use it when the user asks to classify or group contracts by category or
        type. It counts every contract loaded for the period, not only the largest.""")
    public ToolResult contractsByCategory(AgencyPeriod period) {
        ToolError problem = Periods.problem(period.from(), period.to());
        if (problem != null) {
            return problem;
        }
        String cnpj = Periods.document(period.agencyCnpj());
        return new Categories(categories.totals(cnpj, period), coverage.of(cnpj));
    }
}
