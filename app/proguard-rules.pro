# Regras de ofuscação/minificação do SysScan (só valem no build de release).
#
# Regra do projeto: nenhuma classe é carregada por nome.
#   - O RepairEngine abre as telas internas por um mapa estático de Class<*> (activityTargets),
#     não por Class.forName("..."). Se algum dia voltar reflexão por string, é obrigatório
#     adicionar aqui o -keep da classe e testar o APK de release no aparelho.
#   - Os diagnósticos usam apenas APIs do framework e classes referenciadas diretamente,
#     então o R8 consegue renomear tudo sem quebrar nada.

# Preserva nomes de arquivo e números de linha: o app diagnostica travamentos e mostra o
# stack trace ao usuário — sem isso o relatório vira uma pilha de nomes ofuscados.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ViewBinding: os layouts são inflados por nome de arquivo (activity_main.xml -> ActivityMainBinding),
# e o AGP já gera as regras necessárias; mantido explícito para não depender disso.
-keep class com.sysscan.repair.databinding.** { *; }
