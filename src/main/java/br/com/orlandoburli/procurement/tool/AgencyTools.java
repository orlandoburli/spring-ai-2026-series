package br.com.orlandoburli.procurement.tool;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import br.com.orlandoburli.procurement.dao.AgencyDao;
import br.com.orlandoburli.procurement.model.tool.Agencies;
import br.com.orlandoburli.procurement.model.tool.AgencyName;
import br.com.orlandoburli.procurement.model.tool.AgencyQuery;
import br.com.orlandoburli.procurement.model.tool.ToolError;
import br.com.orlandoburli.procurement.model.tool.ToolResult;

/** Finds an agency's CNPJ. */
@Component
@Profile("!worker")
public class AgencyTools implements ContractTool {

    private final AgencyDao agencies;

    public AgencyTools(AgencyDao agencies) {
        this.agencies = agencies;
    }

    @Tool(description = """
        Find public agencies by name. Use it before any other tool when the user names an
        agency instead of giving its CNPJ. Returns at most 5 candidates.""")
    public ToolResult findAgencies(AgencyQuery query) {
        AgencyName name = AgencyName.of(query.name());
        if (name.words().isEmpty()) {
            return new ToolError("give part of the agency's name");
        }
        return new Agencies(agencies.search(name, query.state()));
    }
}
