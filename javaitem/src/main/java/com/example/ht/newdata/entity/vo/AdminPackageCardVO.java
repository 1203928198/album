package com.example.ht.newdata.entity.vo;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;
import java.util.Map;
public class AdminPackageCardVO {
    private Long id;
    private String packageName;
    private BigDecimal packagePrice;
    private Integer cardCount;
    private String description;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Map<String, Object> membershipCards; // key: memberId, value: cardCount
    private List<Long> membershipIds; // key: memberId, value: cardCount

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPackageName() {
        return packageName;
    }

    public void setPackageName(String packageName) {
        this.packageName = packageName;
    }

    public BigDecimal getPackagePrice() {
        return packagePrice;
    }

    public void setPackagePrice(BigDecimal packagePrice) {
        this.packagePrice = packagePrice;
    }

    public Integer getCardCount() {
        return cardCount;
    }

    public void setCardCount(Integer cardCount) {
        this.cardCount = cardCount;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDateTime getCreateTime() {
        return createTime;
    }

    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }

    public LocalDateTime getUpdateTime() {
        return updateTime;
    }

    public void setUpdateTime(LocalDateTime updateTime) {
        this.updateTime = updateTime;
    }

    public Map<String, Object> getMembershipCards() {
        return membershipCards;
    }

    public void setMembershipCards(Map<String, Object> membershipCards) {
        this.membershipCards = membershipCards;
    }

    public List<Long> getMembershipIds() {
        return membershipIds;
    }

    public void setMembershipIds(List<Long> membershipIds) {
        this.membershipIds = membershipIds;
    }
}
