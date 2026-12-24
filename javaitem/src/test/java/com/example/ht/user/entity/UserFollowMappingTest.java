package com.example.ht.user.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.junit.jupiter.api.Assertions.*;

public class UserFollowMappingTest {

    @Test
    void followingIdShouldMapToFollowingIdColumn() throws Exception {
        Field field = UserFollow.class.getDeclaredField("followingId");
        TableField tableField = field.getAnnotation(TableField.class);

        assertNotNull(tableField);
        assertEquals("following_id", tableField.value());
        assertTrue(tableField.exist());
    }

    @Test
    void settersShouldKeepFollowingIdAndFolloweeIdInSync() {
        UserFollow userFollow = new UserFollow();
        userFollow.setFollowingId(123L);
        assertEquals(123L, userFollow.getFollowingId());
        assertEquals(123L, userFollow.getFolloweeId());

        userFollow.setFolloweeId(456L);
        assertEquals(456L, userFollow.getFollowingId());
        assertEquals(456L, userFollow.getFolloweeId());
    }
}

