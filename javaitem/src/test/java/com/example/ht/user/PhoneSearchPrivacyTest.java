package com.example.ht.user;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.example.ht.exception.BusinessException;
import com.example.ht.user.controller.PhoneSearchPrivacyController;
import com.example.ht.user.dto.FollowUserDTO;
import com.example.ht.user.entity.User;
import com.example.ht.user.mapper.UserMapper;
import com.example.ht.user.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class PhoneSearchPrivacyTest {
    private final UserSettingsService settings = mock(UserSettingsService.class);
    private final UserMapper users = mock(UserMapper.class);
    private final UserFollowService follows = mock(UserFollowService.class);
    private final PhoneSearchPrivacyService privacy = new PhoneSearchPrivacyService(settings);
    private final PhoneFriendSearchService search = new PhoneFriendSearchService(users, follows, privacy);

    @BeforeAll static void mapping() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), "phone-privacy"), User.class);
    }
    @AfterEach void logout() { SecurityContextHolder.clearContext(); }
    private User owner() {
        User target = new User(); target.setId(8L); target.setNickname("店主"); target.setPhone("13800000000");
        target.setPassword("private"); target.setOpenid("private-openid"); target.setAvatarUrl("/avatar.png");
        when(users.selectOne(any())).thenReturn(target);
        return target;
    }
    private void login() {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(7L, "", Collections.emptyList()));
    }

    @Test void existingAccountsDefaultToSearchableWithoutAnExtraSetting() {
        owner(); assertEquals(8L, search.search(7L, " 13800000000 ").get(0).getId());
        verify(settings).getSettingValue(8L, "privacy", "allowPhoneSearch");
    }
    @Test void disabledTargetIsIndistinguishableFromMissingUserEvenForAnExistingFollower() {
        owner(); when(settings.getSettingValue(8L,"privacy","allowPhoneSearch")).thenReturn("false");
        assertTrue(search.search(7L,"13800000000").isEmpty()); verifyNoInteractions(follows);
    }
    @Test void malformedSettingDoesNotExposeTheTarget() {
        owner(); when(settings.getSettingValue(8L,"privacy","allowPhoneSearch")).thenReturn("unexpected");
        assertTrue(search.search(7L,"13800000000").isEmpty());
    }
    @Test void togglingIsReadAgainOnEachSearchAndOnlyReadsTheTargetPreference() {
        owner(); when(settings.getSettingValue(8L,"privacy","allowPhoneSearch")).thenReturn("true","false","true");
        assertEquals(1,search.search(7L,"13800000000").size());
        assertTrue(search.search(7L,"13800000000").isEmpty());
        assertEquals(1,search.search(7L,"13800000000").size());
        verify(settings, never()).getSettingValue(eq(7L), anyString(), anyString());
        verify(follows, never()).unfollowUser(anyLong(), anyLong());
    }
    @Test void enabledResultKeepsFollowStateAndNeverIncludesPrivateFields() throws Exception {
        owner(); when(follows.isFollowing(7L,8L)).thenReturn(true);
        List<FollowUserDTO> result=search.search(7L,"13800000000");
        assertTrue(result.get(0).getIsFollowing());
        String json=new ObjectMapper().writeValueAsString(result);
        assertFalse(json.contains("13800000000")); assertFalse(json.contains("password")); assertFalse(json.contains("openid"));
    }
    @Test void invalidAndAnonymousSearchesNeverQueryAccounts() {
        assertThrows(BusinessException.class,()->search.search(null,"13800000000"));
        for(String phone:new String[]{"138000","1380000000","138000000000","%13800000000","abc"})
            assertThrows(BusinessException.class,()->search.search(7L,phone));
        verifyNoInteractions(users,settings,follows);
    }
    @Test void ownAccountDoesNotAppearInTheResults() {
        User self=owner(); self.setId(7L); assertTrue(search.search(7L,"13800000000").isEmpty());
        verifyNoInteractions(settings,follows);
    }
    @Test void failedWriteIsReportedInsteadOfPretendingThePrivacySettingWasSaved() {
        assertThrows(BusinessException.class,()->privacy.setAllowed(7L,false));
    }
    @Test void controllerReadsAndWritesOnlyTheAuthenticatedAccount() {
        login(); when(settings.saveSetting(7L,"privacy","allowPhoneSearch","false")).thenReturn(true);
        PhoneSearchPrivacyController controller=new PhoneSearchPrivacyController(privacy);
        assertTrue(controller.get().getData().getEnabled());
        PhoneSearchPrivacyController.Setting body=new PhoneSearchPrivacyController.Setting(); body.setEnabled(false);
        assertFalse(controller.save(body).getData().getEnabled());
        verify(settings).saveSetting(7L,"privacy","allowPhoneSearch","false");
    }
    @Test void controllerRejectsAnonymousAccess() {
        PhoneSearchPrivacyController controller=new PhoneSearchPrivacyController(privacy);
        assertEquals(401,controller.get().getCode());
        assertEquals(401,controller.save(new PhoneSearchPrivacyController.Setting()).getCode());
        verifyNoInteractions(settings);
    }
    @Test void httpValidatesMissingAndNullEnabledValues() throws Exception {
        login(); MockMvc mvc=MockMvcBuilders.standaloneSetup(new PhoneSearchPrivacyController(privacy)).build();
        mvc.perform(post("/user/settings/phone-search").contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/user/settings/phone-search").contentType("application/json").content("{\"enabled\":null}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(settings);
    }
}
