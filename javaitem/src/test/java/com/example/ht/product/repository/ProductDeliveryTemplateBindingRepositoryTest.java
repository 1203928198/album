package com.example.ht.product.repository;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.example.ht.product.entity.Product;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProductDeliveryTemplateBindingRepositoryTest {

    private JdbcTemplate jdbcTemplate;
    private ProductDeliveryTemplateBindingRepository repository;

    @BeforeEach
    void setUp() {
        jdbcTemplate = mock(JdbcTemplate.class);
        repository = new ProductDeliveryTemplateBindingRepository(jdbcTemplate);
    }

    @Test
    void shouldReadTemplateIdFromSparseBindingTable() {
        when(jdbcTemplate.query(anyString(), any(org.springframework.jdbc.core.RowMapper.class), eq(10L)))
                .thenReturn(Collections.singletonList(88L));

        assertEquals(88L, repository.findTemplateId(10L));
        verify(jdbcTemplate, never()).queryForObject(anyString(), eq(Integer.class));
    }

    @Test
    void shouldUseDefaultTemplateWhenNeitherBindingNorLegacyColumnExists() {
        when(jdbcTemplate.query(anyString(), any(org.springframework.jdbc.core.RowMapper.class), eq(10L)))
                .thenReturn(Collections.emptyList());
        when(jdbcTemplate.queryForObject(anyString(), eq(Integer.class))).thenReturn(0);

        assertNull(repository.findTemplateId(10L));
    }

    @Test
    void shouldUpsertSelectedTemplateWithoutUpdatingProductTable() {
        repository.save(10L, 88L);

        verify(jdbcTemplate).update(anyString(), eq(10L), eq(88L));
    }

    @Test
    void shouldDeleteBindingWhenSelectionIsCleared() {
        repository.save(10L, null);

        verify(jdbcTemplate).update(anyString(), eq(10L));
    }

    @Test
    void productEntityDoesNotSelectLegacyColumnFromCoreTable() throws NoSuchFieldException {
        TableField tableField = Product.class.getDeclaredField("deliveryTemplateId")
                .getAnnotation(TableField.class);

        assertFalse(tableField.exist(), "核心商品表不存在该字段时，实体字段必须标记为非持久化字段");
    }

    @Test
    void mybatisPlusGeneratedProductSelectDoesNotContainLegacyColumn() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "product-regression-test");
        assistant.setCurrentNamespace("com.example.ht.product.mapper.ProductMapper");
        TableInfo tableInfo = TableInfoHelper.initTableInfo(assistant, Product.class);

        assertNotNull(tableInfo);
        assertFalse(tableInfo.getAllSqlSelect().contains("delivery_template_id"),
                "MyBatis-Plus 生成的 sys_product 查询不得包含未存在的 delivery_template_id");
    }
}
