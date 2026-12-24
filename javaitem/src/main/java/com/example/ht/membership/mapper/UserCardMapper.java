package com.example.ht.membership.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.example.ht.entity.UserCard;
import com.example.ht.membership.dto.MembershipCardDTO;
import com.example.ht.membership.dto.UserMembershipDTO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface UserCardMapper extends BaseMapper<UserCard> {
    UserMembershipDTO selectUserMembershipStatus(@Param("userId") Long userId);

    IPage<MembershipCardDTO> selectUserCards(IPage<MembershipCardDTO> page,
                                             @Param("userId") Long userId,
                                             @Param("status") Integer status);

    UserCard selectByCardNoAndPassword(@Param("cardNo") String cardNo,
                                       @Param("cardPassword") String cardPassword);

    int activateCard(@Param("id") Long id,
                     @Param("userId") Long userId,
                     @Param("start") LocalDateTime startTime,
                     @Param("end") LocalDateTime endTime);

    MembershipCardDTO selectUserActiveCard(@Param("userId") Long userId);

    List<MembershipCardDTO> selectExpiringSoonCards(@Param("userId") Long userId);

    int autoExpireCards();
}
