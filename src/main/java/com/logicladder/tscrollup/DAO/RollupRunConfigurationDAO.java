package com.logicladder.tscrollup.DAO;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import com.logicladder.tscrollup.model.RollupRunConfiguration;

@Component
public class RollupRunConfigurationDAO {

	private JdbcTemplate jdbcTemplate;

	public RollupRunConfigurationDAO(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public List<RollupRunConfiguration> findMatchingRollupConfig(RollupRunConfiguration rollupRunConfig) {
		String sql = "select id, entity_id, layout_id, source_or_load, rollup_source FROM rollup_run_configuration where entity_id = "
				+ rollupRunConfig.getEntityId() + " AND rollup_interval_key = '" + rollupRunConfig.getRollupIntervalKey()
				+ "' AND source_or_load = '" + rollupRunConfig.getSourceLoad() + "' AND parameter_std_id = "
				+ rollupRunConfig.getParameterStd().getId();

		StringBuilder sb = new StringBuilder(sql);

		List<RollupRunConfiguration> rollupConfig = jdbcTemplate.query(sb.toString(), new RollupRunConfigMapper());

		return rollupConfig;

	}

	private static class RollupRunConfigMapper implements RowMapper<RollupRunConfiguration> {
		@Override
		public RollupRunConfiguration mapRow(ResultSet rs, int rowNum) throws SQLException {
			RollupRunConfiguration config = new RollupRunConfiguration();
			config.setId(rs.getLong("id"));
			config.setEntityId(rs.getLong("entity_id"));
			config.setLayoutId(rs.getLong("layout_id"));
			config.setSourceLoad(rs.getString("source_or_load"));
			config.setRollupSrc(rs.getString("rollup_source"));
			return config;
		}
	}
}
