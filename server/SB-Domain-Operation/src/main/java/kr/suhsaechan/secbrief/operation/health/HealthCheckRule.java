package kr.suhsaechan.secbrief.operation.health;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import kr.suhsaechan.secbrief.common.entity.BaseEntity;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 대상별 기준 조정 1행 (#167): 감시 항목 + 대상 > 켜기, 기준값 (null 이면 설정 화면 기본값)
 * 행이 없으면 켜짐 + 기본값
 */
@Entity
@Table(name = "health_check_rule")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class HealthCheckRule extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 48)
    private String monitorCode;

    @Column(nullable = false, length = HealthIncident.MAXIMUM_TARGET_KEY_LENGTH)
    private String targetKey;

    @Column(nullable = false)
    private boolean isEnabled;

    @Column(precision = 12, scale = 3)
    private BigDecimal thresholdValue;

    @Column(nullable = false, length = 50)
    private String updatedBy;

    public static HealthCheckRule create(String monitorCode, String targetKey) {
        HealthCheckRule rule = new HealthCheckRule();
        rule.monitorCode = monitorCode;
        rule.targetKey = targetKey;
        rule.isEnabled = true;
        return rule;
    }

    public void change(boolean isEnabled, BigDecimal thresholdValue, String updatedBy) {
        this.isEnabled = isEnabled;
        this.thresholdValue = thresholdValue;
        this.updatedBy = updatedBy;
    }

    /** 기본값과 같은 행인지 (켜짐 + 기준값 없음: 행을 지워도 동작이 같음) */
    public boolean isSameAsDefault() {
        return isEnabled && thresholdValue == null;
    }
}
