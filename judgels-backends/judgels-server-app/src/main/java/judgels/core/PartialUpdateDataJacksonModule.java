package judgels.core;

import com.fasterxml.jackson.databind.BeanDescription;
import com.fasterxml.jackson.databind.DeserializationConfig;
import com.fasterxml.jackson.databind.deser.BeanDeserializerBuilder;
import com.fasterxml.jackson.databind.deser.BeanDeserializerModifier;
import com.fasterxml.jackson.databind.deser.SettableBeanProperty;
import com.fasterxml.jackson.databind.deser.impl.NullsFailProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.google.common.collect.ImmutableList;
import judgels.core.api.PartialUpdateData;

/** Rejects a null in a {@link PartialUpdateData}; see {@link InvalidJsonExceptionMapper} for the response. */
public class PartialUpdateDataJacksonModule extends SimpleModule {
    public PartialUpdateDataJacksonModule() {
        super(PartialUpdateDataJacksonModule.class.getSimpleName());

        setDeserializerModifier(new BeanDeserializerModifier() {
            @Override
            public BeanDeserializerBuilder updateBuilder(
                    DeserializationConfig config,
                    BeanDescription beanDesc,
                    BeanDeserializerBuilder builder) {

                if (PartialUpdateData.class.isAssignableFrom(beanDesc.getBeanClass())) {
                    for (SettableBeanProperty property : ImmutableList.copyOf(builder.getProperties())) {
                        builder.addOrReplaceProperty(
                                property.withNullProvider(NullsFailProvider.constructForProperty(property)),
                                true);
                    }
                }
                return builder;
            }
        });
    }
}
