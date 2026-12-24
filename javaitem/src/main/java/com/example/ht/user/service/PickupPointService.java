package com.example.ht.user.service;

import com.example.ht.user.entity.PickupPoint;
import java.util.List;

public interface PickupPointService {

    List<PickupPoint> listByUserId(Long userId);

    PickupPoint getByIdAndUser(Long userId, Long id);

    Long create(Long userId, PickupPoint point);

    boolean update(Long userId, Long id, PickupPoint point);

    boolean delete(Long userId, Long id);

    boolean setDefault(Long userId, Long id);
}