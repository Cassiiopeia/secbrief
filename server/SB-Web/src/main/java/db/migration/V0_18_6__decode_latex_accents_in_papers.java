package db.migration;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Objects;
import kr.suhsaechan.secbrief.advisory.paper.LatexAccentDecoder;
import kr.suhsaechan.secbrief.advisory.paper.PaperTitleKey;
import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

/**
 * 저장된 논문 제목·저자의 LaTeX 악센트 풀기 (D\"orre > Dörre, #200): 백슬래시 있는 행 > 수집과 같은 변환 > 바뀐 행만 저장
 * 제목 키도 다시 계산, Java 마이그레이션: 수집과 같은 변환 함수(LatexAccentDecoder) 한 곳을 쓰려고
 */
public class V0_18_6__decode_latex_accents_in_papers extends BaseJavaMigration {

    // chr(92): 백슬래시 (LIKE 에서는 이스케이프 문자라 strpos 로 찾음)
    private static final String SELECT_PAPERS_WITH_BACKSLASH = "select id, title, author_names from paper "
            + "where strpos(title, chr(92)) > 0 or strpos(author_names, chr(92)) > 0";
    private static final String UPDATE_PAPER_TEXT = "update paper set title = ?, title_key = ?, author_names = ? where id = ?";

    @Override
    public void migrate(Context context) throws SQLException {
        Connection connection = context.getConnection();
        try (PreparedStatement selectStatement = connection.prepareStatement(SELECT_PAPERS_WITH_BACKSLASH);
                PreparedStatement updateStatement = connection.prepareStatement(UPDATE_PAPER_TEXT);
                ResultSet papers = selectStatement.executeQuery()) {
            while (papers.next()) {
                addUpdateIfDecoded(updateStatement, papers);
            }
            updateStatement.executeBatch();
        }
    }

    // 변환 결과가 같으면 건너뜀 (수식 명령만 있는 제목 등)
    private static void addUpdateIfDecoded(PreparedStatement updateStatement, ResultSet paper) throws SQLException {
        String title = paper.getString("title");
        String authorNames = paper.getString("author_names");
        String decodedTitle = LatexAccentDecoder.toUnicodeText(title);
        String decodedAuthorNames = LatexAccentDecoder.toUnicodeText(authorNames);
        if (Objects.equals(title, decodedTitle) && Objects.equals(authorNames, decodedAuthorNames)) {
            return;
        }
        updateStatement.setString(1, decodedTitle);
        updateStatement.setString(2, PaperTitleKey.of(decodedTitle));
        updateStatement.setString(3, decodedAuthorNames);
        updateStatement.setLong(4, paper.getLong("id"));
        updateStatement.addBatch();
    }
}
