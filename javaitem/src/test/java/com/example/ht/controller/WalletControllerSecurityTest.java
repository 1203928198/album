package com.example.ht.controller;

import com.example.ht.commission.service.CommissionService;
import com.example.ht.dto.TransactionRecordDTO;
import com.example.ht.dto.TransactionRecordQueryDTO;
import com.example.ht.mapper.WithdrawalInstructionsDisplayMapper;
import com.example.ht.security.SecurityUserUtil;
import com.example.ht.service.DouhongPaymentService;
import com.example.ht.service.WalletService;
import com.example.ht.service.WechatWithdrawService;
import com.example.ht.sms.service.SmsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class WalletControllerSecurityTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void exportAlwaysUsesTheCurrentUsersId() {
        WalletService walletService = mock(WalletService.class);
        when(walletService.exportTransactionRecords(any(TransactionRecordQueryDTO.class)))
                .thenReturn(new byte[] {1});
        WalletController controller = controller(walletService);
        authenticateAs(73L);

        TransactionRecordQueryDTO query = new TransactionRecordQueryDTO();
        query.setUserId(99L);
        ResponseEntity<byte[]> response = controller.exportTransactionRecords(query);

        ArgumentCaptor<TransactionRecordQueryDTO> captor = ArgumentCaptor.forClass(TransactionRecordQueryDTO.class);
        verify(walletService).exportTransactionRecords(captor.capture());
        assertEquals(Long.valueOf(73L), captor.getValue().getUserId());
        assertEquals(200, response.getStatusCodeValue());
    }

    @Test
    void detailIgnoresUserIdProvidedInThePath() {
        WalletService walletService = mock(WalletService.class);
        TransactionRecordDTO expected = new TransactionRecordDTO();
        when(walletService.getTransactionRecordDetail(73L, 1001L)).thenReturn(expected);
        WalletController controller = controller(walletService);
        authenticateAs(73L);

        TransactionRecordDTO actual = controller.getTransactionRecordDetail(99L, 1001L);

        assertEquals(expected, actual);
        verify(walletService).getTransactionRecordDetail(eq(73L), eq(1001L));
    }

    private WalletController controller(WalletService walletService) {
        return new WalletController(
                new com.example.ht.service.WithdrawalInstructionsService(
                        mock(com.example.ht.newdata.service.SystemConfigService.class),
                        mock(WithdrawalInstructionsDisplayMapper.class)),
                walletService,
                mock(WechatWithdrawService.class),
                mock(DouhongPaymentService.class),
                mock(CommissionService.class),
                mock(SmsService.class));
    }

    private void authenticateAs(Long userId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(String.valueOf(userId), null));
        assertEquals(userId, SecurityUserUtil.currentUserIdOrNull());
    }

    @Test
    void withdrawalInstructionsKeepSelfAndCommissionSeparate() {
        com.example.ht.newdata.service.SystemConfigService config = mock(com.example.ht.newdata.service.SystemConfigService.class);
        com.example.ht.service.WithdrawalInstructionsService service = new com.example.ht.service.WithdrawalInstructionsService(
                config, mock(WithdrawalInstructionsDisplayMapper.class));
        assertEquals(true, service.getInstructions(1).contains("银行卡"));
        assertEquals(true, service.getInstructions(2).contains("微信零钱"));
        when(config.getConfigValueByKey(com.example.ht.service.WithdrawalInstructionsService.SELF_KEY)).thenReturn("自营新说明");
        when(config.getConfigValueByKey(com.example.ht.service.WithdrawalInstructionsService.COMMISSION_KEY)).thenReturn("佣金新说明\n下一行");
        assertEquals("自营新说明", service.getInstructions(1));
        assertEquals("佣金新说明\n下一行", service.getInstructions(2));
    }
    @Test
    void businessTypeStatisticsAcceptsDatabaseVarchar() {
        java.util.Map<String, Object> row = new java.util.HashMap<>();
        row.put("business_type", "4");
        row.put("total_amount", new java.math.BigDecimal("0.10"));
        row.put("count", 8L);
        com.example.ht.dto.TransactionStatisticsDTO.BusinessTypeStatistics stats =
                org.springframework.test.util.ReflectionTestUtils.invokeMethod(
                        new com.example.ht.service.impl.WalletServiceImpl(), "convertToBusinessTypeStats", row);
        assertEquals(Integer.valueOf(4), stats.getBusinessType());
        assertEquals(new java.math.BigDecimal("0.10"), stats.getTotalAmount());
        assertEquals(Long.valueOf(8), stats.getCount());
    }
    @Test
    void legacyTransactionAmountIsNotReplacedByDefaultZeroCent() {
        com.example.ht.entity.TransactionRecord record = new com.example.ht.entity.TransactionRecord();
        record.setAmount(new java.math.BigDecimal("0.10"));
        record.setAmountCent(0L);
        record.setTransactionType(2);
        record.setBusinessType(4);
        record.setStatus(5);
        TransactionRecordDTO dto = org.springframework.test.util.ReflectionTestUtils.invokeMethod(
                new com.example.ht.service.impl.WalletServiceImpl(), "convertToDTO", record);
        assertEquals("-0.10", dto.getAmount());
    }
    @Test
    void incomeTransactionRetainsPositiveAmount() {
        com.example.ht.entity.TransactionRecord record = new com.example.ht.entity.TransactionRecord();
        record.setAmount(new java.math.BigDecimal("12.50"));
        record.setAmountCent(1250L);
        record.setTransactionType(1);
        record.setBusinessType(1);
        record.setStatus(1);
        TransactionRecordDTO dto = org.springframework.test.util.ReflectionTestUtils.invokeMethod(
                new com.example.ht.service.impl.WalletServiceImpl(), "convertToDTO", record);
        assertEquals("+12.50", dto.getAmount());
    }
}
