package com.logicladder.tscrollup.DAO;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import com.logicladder.tscrollup.model.RollupRunHistory;

@Component
public class RollupRunHistoryDAO {

	private JdbcTemplate jdbcTemplate;

	public RollupRunHistoryDAO(JdbcTemplate jdbcTemplate) {
		this.jdbcTemplate = jdbcTemplate;
	}

	public List<RollupRunHistory> getRollupRunHistory(Long rollupRunConfigID, boolean limit, String lastRunAt) {

		String sql = "select id, rollup_run_at, generated_from, generated_upto FROM rollup_run_history where rollup_run_config_id = "
				+ rollupRunConfigID;

		StringBuilder sb = new StringBuilder(sql);

		if (limit) {
			sb.append(" Order BY rollup_run_at desc limit 1");
		}

		if (lastRunAt != null) {
			sb.append(" and rollup_run_at > '" + lastRunAt + "'");
		}

		List<RollupRunHistory> rollupHistory = jdbcTemplate.query(sb.toString(), new RollupRunHistoryMapper());

		return rollupHistory;
	}

	private static class RollupRunHistoryMapper implements RowMapper<RollupRunHistory> {
		@Override
		public RollupRunHistory mapRow(ResultSet rs, int rowNum) throws SQLException {
			RollupRunHistory history = new RollupRunHistory();
			history.setId(rs.getLong("id"));
			history.setRunAt(rs.getTimestamp("rollup_run_at").toLocalDateTime());
			history.setGeneratedFrom(rs.getTimestamp("generated_from").toLocalDateTime());
			history.setGeneratedUpto(rs.getTimestamp("generated_upto").toLocalDateTime());
			return history;
		}
	}

}