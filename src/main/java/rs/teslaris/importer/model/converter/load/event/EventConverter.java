package rs.teslaris.importer.model.converter.load.event;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.dto.document.ConferenceDTO;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.oaipmh.event.Event;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.core.util.oaipmh.OAIPMHParseUtility;
import rs.teslaris.importer.model.converter.load.commontypes.MultilingualContentConverter;
import rs.teslaris.importer.utility.RecordConverter;

@Component
@RequiredArgsConstructor
public class EventConverter implements RecordConverter<Event, ConferenceDTO> {

    private final MultilingualContentConverter multilingualContentConverter;

    private final CountryService countryService;


    @Override
    public ConferenceDTO toDTO(Event record) {
        if (!record.getEventType().getValue().endsWith("Conference")) {
            return null;
        }

        var dto = new ConferenceDTO();
        dto.setOldId(OAIPMHParseUtility.parseBISISID(record.getOldId()));

        dto.setName(multilingualContentConverter.toDTO(record.getEventName()));
        dto.setPlace(multilingualContentConverter.toDTO(record.getPlace()));
        dto.setDescription(multilingualContentConverter.toDTO(record.getDescription()));

        var countryOptional = countryService.findCountryByName(record.getCountry());
        countryOptional.ifPresent(country -> dto.setCountryId(country.getId()));

        if (Objects.nonNull(record.getKeywords())) {
            dto.setKeywords(multilingualContentConverter.toDTO(
                OAIPMHParseUtility.groupParsedMultilingualKeywords(record.getKeywords())));
        } else {
            dto.setKeywords(new ArrayList<>());
        }

        var formatter = new SimpleDateFormat("yyyy-MM-dd");
        try {
            var start = LocalDate.ofInstant(formatter.parse(record.getStartDate()).toInstant(),
                ZoneId.systemDefault());
            var end = LocalDate.ofInstant(formatter.parse(record.getEndDate()).toInstant(),
                ZoneId.systemDefault());

            // In old CRIS, unknown exact date was modeled as like the event took place on 1.1.
            // This code translates that approach into ours (makes the event last a whole year)
            if (start.getDayOfYear() == 1 && end.getDayOfYear() == 1) {
                end = LocalDate.of(end.getYear(), 12, 31);
            }

            var period = FlexibleDate.fromPeriod(start, end);
            dto.setDateFrom(FlexibleDateConverter.toDTO(period[0]));
            dto.setDateTo(FlexibleDateConverter.toDTO(period[1]));
        } catch (ParseException e) {
            // pass
        }

        dto.setNameAbbreviation(new ArrayList<>());
        dto.setSerialEvent(false);
        dto.setContributions(new ArrayList<>());

        dto.setNumber(record.getNumber());

        return dto;
    }
}
