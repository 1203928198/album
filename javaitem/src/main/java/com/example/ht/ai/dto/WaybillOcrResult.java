package com.example.ht.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * @author Truman
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class WaybillOcrResult {

    private List<String> barCode;

    private List<String> waybillNumber;

    private List<String> threeSegmentCode;

    private List<String> recipientName;

    private List<String> senderName;

    private List<String> recipientAddr;

    private List<String> senderAddr;

    private List<String> recipientPhone;

    private List<String> senderPhone;
}
