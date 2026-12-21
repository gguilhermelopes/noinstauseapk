# Selectors é lido do JSON via kotlinx.serialization (o plugin gera o serializer; as regras
# da própria biblioteca cobrem o resto). Mantém os nomes dos campos, que são as chaves do JSON.
-keep class com.noinstause.service.Selectors { *; }
