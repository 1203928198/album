package com.example.ht.newdata.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.ht.membership.dto.AdminCardSecretDTO;
import com.example.ht.newdata.entity.AdminCardSecret;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.apache.ibatis.annotations.Param;


import java.util.List;

@Mapper
public interface AdminCardSecretMapper extends BaseMapper<AdminCardSecret> {
    @Select("select * from admin_card_secret where card_account = #{cardAccount} and deleted = 0")
    AdminCardSecret findByCardAccount(String cardAccount);

   // @Select("select a.card_account,a.is_activated,b.package_name from admin_card_secret as a join admin_package b ON a.package_id = b.id  where member_id = #{memberId}")
    //@Select("select card_account,is_activated from admin_card_secret where member_id = #{memberId}")
    IPage<AdminCardSecretDTO> selectUserCards(IPage<AdminCardSecretDTO> page,
                                              @Param("memberId") Long memberId,
                                              @Param("isActivated") Long isActivated,
                                              @Param("cardType") Integer cardType);
    
    @Select("select * from admin_card_secret where user_id = #{userId} and deleted = 0")
    List<AdminCardSecret> findByUserId(Integer userId);
    
    @Select("select * from admin_card_secret where is_activated = #{isActivated} and deleted = 0")
    List<AdminCardSecret> findByActivatedStatus(Integer isActivated);

    @Select("select * from admin_card_secret where card_account = #{cardAccount} and card_type = #{cardType} and deleted = 0")
    AdminCardSecret findByCardAccountAndType(@Param("cardAccount") String cardAccount, @Param("cardType") Integer cardType);



}