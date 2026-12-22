package kr.suhsaechan.secbrief.common.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import kr.suhsaechan.secbrief.common.config.SystemConfigView.ConfigValueSource;
import kr.suhsaechan.secbrief.common.crypto.SecretCipher;
import kr.suhsaechan.secbrief.common.exception.CustomException;
import kr.suhsaechan.secbrief.common.exception.constant.ErrorCode;
import org.junit.jupiter.api.Test;

/**
 * 설정 저장소의 비밀값 (메모리 가짜 저장소): 암호문으로만 저장, 화면용 값은 가림, 이력은 있음·없음만,
 * 마스터 키가 없으면 저장 거부·읽기는 없음, 다른 설정 키의 암호문은 읽지 못함
 */
class SystemConfigSecretTest {

    private static final String ACTOR = "admin";
    private static final String SECRET_VALUE = "[{\"id\":\"a1b2c3d4\",\"nickname\":\"운영\",\"apiKey\":\"sk-test-000\",\"isEnabled\":true}]";

    private final InMemorySystemConfigStore store = new InMemorySystemConfigStore();
    private final SystemConfigService service = store.createService();

    @Test
    void viewsNeverExposeSecretPlainTextOrCipherText() {
        service.update(ConfigKey.ANTHROPIC_API_KEYS, SECRET_VALUE, ACTOR, null);
        service.update(ConfigKey.AI_TITLE_BATCH_SIZE, "50", ACTOR, null);
        store.environment.setProperty("secbrief.summary.daily-limit", "150");

        List<SystemConfigView> views = service.findViews();

        assertThat(views).extracting(SystemConfigView::key).containsExactly(ConfigKey.values());
        SystemConfigView secretView = InMemorySystemConfigStore.findView(views, ConfigKey.ANTHROPIC_API_KEYS);
        assertThat(secretView.hasSecretValue()).isTrue();
        assertThat(secretView.isStored()).isTrue();
        assertThat(secretView.displayValue()).isEqualTo("••••");
        assertThat(views).allSatisfy(view -> assertThat(view.toString()).doesNotContain("sk-test").doesNotContain("enc:v1:"));

        SystemConfigView storedView = InMemorySystemConfigStore.findView(views, ConfigKey.AI_TITLE_BATCH_SIZE);
        assertThat(storedView.displayValue()).isEqualTo("50");
        assertThat(storedView.defaultValue()).isEqualTo("20");
        assertThat(storedView.valueSource()).isEqualTo(ConfigValueSource.STORED);
        SystemConfigView deployPropertyView = InMemorySystemConfigStore.findView(views, ConfigKey.SUMMARY_DAILY_LIMIT);
        assertThat(deployPropertyView.displayValue()).isEqualTo("150");
        assertThat(deployPropertyView.isStored()).isFalse();
        assertThat(deployPropertyView.valueSource()).isEqualTo(ConfigValueSource.DEPLOY_PROPERTY);
        assertThat(InMemorySystemConfigStore.findView(views, ConfigKey.SUMMARY_BATCH_SIZE).valueSource()).isEqualTo(ConfigValueSource.CODE_DEFAULT);
    }
}
