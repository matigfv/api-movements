package api.m2.movements.application.subscriptions;

import api.m2.movements.domain.currencies.Currency;
import api.m2.movements.domain.subscriptions.Subscription;
import api.m2.movements.dto.subscriptions.SubscriptionRecord;
import api.m2.movements.dto.subscriptions.SubscriptionToAdd;
import api.m2.movements.dto.subscriptions.UpdateSubscriptionRecord;
import api.m2.movements.application.currencies.CurrencyAddService;
import org.mapstruct.BeanMapping;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.Named;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SubscriptionMapper {
    @Mapping(target = "currency", source = "currency.symbol", qualifiedByName = "mapCurrency")
    @Mapping(target = "lastPayment", expression = "java(subscriptionToAdd.isPaid() != null "
            + "&& subscriptionToAdd.isPaid() ? subscriptionToAdd.lastPayment() : null)")
    Subscription toEntity(SubscriptionToAdd subscriptionToAdd, @Context CurrencyAddService currencyAddService);

    @Mapping(target = "isPaid", expression = "java(subscription.getIsPaid())")
    @Mapping(target = "workspaceName", source = "workspaceName")
    @Mapping(target = "user", source = "user")
    SubscriptionRecord toRecord(Subscription subscription, String workspaceName, String user);

    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    @Mapping(target = "currency", ignore = true)
    @Mapping(target = "workspaceId", ignore = true)
    void updateMovement(UpdateSubscriptionRecord changesToMovement, @MappingTarget Subscription subscription);

    @Named("mapCurrency")
    default Currency mapCurrency(String symbol, @Context CurrencyAddService currencyAddService) {
        if (symbol == null) {
            return null;
        }
        return currencyAddService.findBySymbol(symbol);
    }
}

