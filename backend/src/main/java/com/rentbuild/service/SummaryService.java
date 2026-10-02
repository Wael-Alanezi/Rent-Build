package com.rentbuild.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.rentbuild.dto.SummaryResponse;
import com.rentbuild.entity.BookingStatus;
import com.rentbuild.entity.Role;
import com.rentbuild.repository.BookingRepository;
import com.rentbuild.security.CurrentUser;

@Service
public class SummaryService {

    private final ConversationService conversationService;
    private final BookingRepository bookingRepository;

    public SummaryService(ConversationService conversationService, BookingRepository bookingRepository) {
        this.conversationService = conversationService;
        this.bookingRepository = bookingRepository;
    }

    @Transactional(readOnly = true)
    public SummaryResponse summary(CurrentUser user) {
        if (user.is(Role.ADMIN)) {
            return new SummaryResponse(0, 0, 0);
        }
        long unread = conversationService.unreadCount(user);
        long pending = user.is(Role.OWNER)
                ? bookingRepository.countByVehicleOwnerIdAndStatus(user.id(), BookingStatus.PENDING) : 0;
        long awaiting = user.is(Role.RENTER)
                ? bookingRepository.countByRenterIdAndStatus(user.id(), BookingStatus.APPROVED) : 0;
        return new SummaryResponse(unread, pending, awaiting);
    }
}
