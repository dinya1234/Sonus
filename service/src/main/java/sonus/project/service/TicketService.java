package sonus.project.service;

import sonus.project.common.validation.ValidationUtils;
import sonus.project.dto.ticket.ScanTicketRequest;
import sonus.project.dto.ticket.TestTicketResponse;
import sonus.project.dto.ticket.TicketImportItem;
import sonus.project.dto.ticket.TicketImportRequest;
import sonus.project.dto.ticket.TicketImportResponse;
import sonus.project.dto.ticket.TicketScanResponse;
import sonus.project.entity.Concert;
import sonus.project.entity.ConcertRole;
import sonus.project.entity.ConcertStatus;
import sonus.project.entity.ConcertTiming;
import sonus.project.entity.Ticket;
import sonus.project.entity.TimingType;
import sonus.project.entity.User;
import sonus.project.exception.BadRequestException;
import sonus.project.exception.ConflictException;
import sonus.project.exception.NotFoundException;
import sonus.project.repository.ConcertTimingRepository;
import sonus.project.repository.TicketRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class TicketService {

    private static final int MAX_IMPORT_SIZE = 5000;

    private final TicketRepository ticketRepository;
    private final ConcertTimingRepository timingRepository;
    private final ConcertAccessService accessService;

    public TicketService(
            TicketRepository ticketRepository,
            ConcertTimingRepository timingRepository,
            ConcertAccessService accessService
    ) {
        this.ticketRepository = ticketRepository;
        this.timingRepository = timingRepository;
        this.accessService = accessService;
    }

    @Transactional
    public TicketScanResponse scan(UUID actorId, UUID concertId, ScanTicketRequest request) {
        User scanner = accessService.requireAnyRoleUser(
                actorId,
                concertId,
                ConcertRole.SCAN,
                ConcertRole.CONCERT_ADMIN,
                ConcertRole.MANAGER
        );
                        Concert concert = accessService.requireConcertForUpdate(concertId);

        ScanTicketRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        String code = ValidationUtils.requireText(safeRequest.code(), "Код билета", 512);

        if (concert.getStatus() != ConcertStatus.PUBLISHED) {
            throw new ConflictException(
                    "CONCERT_NOT_ACTIVE",
                    "Сканирование доступно только для опубликованного концерта"
            );
        }

        Instant now = Instant.now();
        ConcertTiming doorsOpen = timingRepository.findFirstByConcertIdAndTypeOrderByStartsAtAsc(
                concertId,
                TimingType.DOORS_OPEN
        ).orElseThrow(() -> new ConflictException(
                "SCAN_NOT_OPEN",
                "Время открытия входа не задано в тайминге концерта"
        ));
        if (now.isBefore(doorsOpen.getStartsAt())) {
            throw new ConflictException("SCAN_NOT_OPEN", "Вход на концерт ещё не открыт");
        }

        Ticket ticket = ticketRepository.findForScanByQrCode(concertId, code)
                .or(() -> ticketRepository.findForScanByNumber(concertId, code))
                .orElseThrow(() -> new NotFoundException(
                        "TICKET_NOT_FOUND",
                        "Билет не найден для этого концерта"
                ));

        if (ticket.isUsed()) {
            throw new ConflictException(
                    "TICKET_ALREADY_USED",
                    "Билет уже использован"
            );
        }

        ticket.setUsed(true);
        ticket.setUsedAt(now);
        ticket.setScannedBy(scanner);
        return TicketScanResponse.from(ticket);
    }

    @Transactional
    public TicketImportResponse importTickets(
            UUID actorId,
            UUID concertId,
            TicketImportRequest request
    ) {
        accessService.requireManagerOfConcert(actorId, concertId);
        Concert concert = accessService.requireConcert(concertId);

        TicketImportRequest safeRequest = ValidationUtils.requireField(request, "Тело запроса");
        List<TicketImportItem> items = safeRequest.tickets();
        if (items == null || items.isEmpty()) {
            throw new BadRequestException("VALIDATION_ERROR", "Список билетов не может быть пустым");
        }
        if (items.size() > MAX_IMPORT_SIZE) {
            throw new BadRequestException(
                    "VALIDATION_ERROR",
                    "За один раз можно импортировать не более " + MAX_IMPORT_SIZE + " билетов"
            );
        }

        ticketRepository.lockImport("ticket-import:" + concertId);

                        Set<String> requestCodes = new HashSet<>();
        List<TicketImportItem> candidates = new ArrayList<>();
        int skipped = 0;

        for (TicketImportItem item : items) {
            if (item == null) {
                skipped++;
                continue;
            }
            String number = ValidationUtils.requireText(item.number(), "Номер билета", 100);
            String qrCode = ValidationUtils.requireText(item.qrCode(), "QR-код билета", 512);
            if (!requestCodes.add(number) || !requestCodes.add(qrCode)) {
                skipped++;
                continue;
            }
            candidates.add(new TicketImportItem(number, qrCode));
        }

        Set<String> existingCodes = ticketRepository
                .findByConcertIdAndNumberIn(concertId, requestCodes)
                .stream()
                .map(Ticket::getNumber)
                .collect(Collectors.toSet());
        existingCodes.addAll(ticketRepository
                .findByConcertIdAndQrCodeIn(concertId, requestCodes)
                .stream()
                .map(Ticket::getQrCode)
                .collect(Collectors.toSet()));

        List<Ticket> toSave = new ArrayList<>();
        for (TicketImportItem candidate : candidates) {
            if (existingCodes.contains(candidate.number())
                    || existingCodes.contains(candidate.qrCode())) {
                skipped++;
                continue;
            }
            Ticket ticket = new Ticket();
            ticket.setConcert(concert);
            ticket.setNumber(candidate.number());
            ticket.setQrCode(candidate.qrCode());
            ticket.setUsed(false);
            toSave.add(ticket);
        }

        ticketRepository.saveAll(toSave);
        return new TicketImportResponse(concertId, toSave.size(), skipped);
    }

    @Transactional
    public TestTicketResponse createTestTicket(UUID actorId, UUID concertId) {
        accessService.requireManagerOfConcert(actorId, concertId);
        Concert concert = accessService.requireConcertForUpdate(concertId);

        Instant now = Instant.now();
        concert.setStatus(ConcertStatus.PUBLISHED);

        ConcertTiming doorsOpen = timingRepository
                .findFirstByConcertIdAndTypeOrderByStartsAtAsc(concertId, TimingType.DOORS_OPEN)
                .orElseGet(() -> {
                    ConcertTiming timing = new ConcertTiming();
                    timing.setConcert(concert);
                    timing.setTitle("Открытие входа (тест)");
                    timing.setType(TimingType.DOORS_OPEN);
                    timing.setSortOrder(0);
                    return timing;
                });
        if (doorsOpen.getStartsAt() == null || doorsOpen.getStartsAt().isAfter(now)) {
            doorsOpen.setStartsAt(now.minusSeconds(60));
        }
        timingRepository.save(doorsOpen);

        String suffix = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 12)
                .toUpperCase(Locale.ROOT);
        String number = uniqueCode(concertId, "TEST-" + suffix);
        String qrCode = uniqueCode(concertId, "Sonus-TEST-" + suffix);

        Ticket ticket = new Ticket();
        ticket.setConcert(concert);
        ticket.setNumber(number);
        ticket.setQrCode(qrCode);
        ticket.setUsed(false);
        ticketRepository.save(ticket);

        return new TestTicketResponse(
                concertId,
                ticket.getId(),
                number,
                qrCode,
                concert.getTitle(),
                concert.getStatus().name(),
                doorsOpen.getStartsAt()
        );
    }

    private String uniqueCode(UUID concertId, String candidate) {
        String code = candidate;
        int attempt = 0;
        while (ticketRepository.findByConcertIdAndNumber(concertId, code).isPresent()) {
            attempt++;
            code = candidate + "-" + attempt;
        }
        return code;
    }
}
