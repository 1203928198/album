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
public class QrcodeOcrResult {

    private List<String> res;
}
