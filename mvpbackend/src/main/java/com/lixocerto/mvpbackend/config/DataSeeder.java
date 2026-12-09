package com.lixocerto.mvpbackend.config;

import com.lixocerto.mvpbackend.model.CategoriaLixo;
import com.lixocerto.mvpbackend.model.InstrucaoDescarte;
import com.lixocerto.mvpbackend.model.Lixo;
import com.lixocerto.mvpbackend.model.PontoDescarte;
import com.lixocerto.mvpbackend.repositories.CategoriaLixoRepository;
import com.lixocerto.mvpbackend.repositories.InstrucaoDescarteRepository;
import com.lixocerto.mvpbackend.repositories.LixoRepository;
import com.lixocerto.mvpbackend.repositories.PontoDescarteRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Carga inicial. Só roda com o banco vazio e pode ser desligada com app.seed.enabled=false.
 *
 * - Catálogo (categorias, instruções, lixos): dados levantados pelo grupo (os mesmos dos antigos
 *   scripts insert_*.sql), carregados via JPA. Os números passados a categoria(...) e instrucao(...)
 *   são os ids originais dos scripts, usados só para ligar um lixo à sua categoria e instrução.
 *   Complementos feitos depois: palavras-chave (busca por texto) e seco/úmido de cada lixo.
 * - Ecopontos: lidos de src/main/resources/ecopontos.csv.
 *
 * Por que via JPA e não por INSERT com id fixo: o SQL depende da ordem das colunas da tabela e não
 * avança a sequência do id, o que quebraria o POST de novos registros depois.
 */
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements CommandLineRunner {

    private final CategoriaLixoRepository categorias;
    private final InstrucaoDescarteRepository instrucoes;
    private final LixoRepository lixos;
    private final PontoDescarteRepository pontos;

    private final Map<Integer, CategoriaLixo> categoriasPorId = new HashMap<>();
    private final Map<Integer, InstrucaoDescarte> instrucoesPorId = new HashMap<>();

    public DataSeeder(CategoriaLixoRepository categorias, InstrucaoDescarteRepository instrucoes,
                      LixoRepository lixos, PontoDescarteRepository pontos) {
        this.categorias = categorias;
        this.instrucoes = instrucoes;
        this.lixos = lixos;
        this.pontos = pontos;
    }

    @Override
    @Transactional
    public void run(String... args) {
        carregarCatalogo();
        carregarEcopontos();
    }

    // ---------------- catálogo ----------------

    private void carregarCatalogo() {
        if (categorias.count() > 0) return;

        // categorias: (id original, descrição, grupo)
        categoria(1, "Resíduos de origem biológica, como restos de alimentos, cascas de frutas e legumes, e folhas", "Orgânico");
        categoria(2, "Materiais que podem ser transformados em novos produtos", "Reciclável");
        categoria(3, "Itens que apresentam riscos à saúde ou ao meio ambiente por conterem substâncias tóxicas", "Perigoso");
        categoria(4, "O que não pode mais ser reaproveitado ou reciclado e deve ir para os aterros sanitários", "Rejeito");

        // instruções de descarte: (id original, cor, instrução, sugestão de reciclagem)
        // 1 - Papel e papelão
        instrucao(1, "AZUL",
                "Descarte papéis e papelões limpos e secos, dobre caixas de papelão para reduzir o volume, retire restos de alimentos, plásticos e outros materiais das embalagens. Evite descartar papéis engordurados, molhados ou contaminados e sempre que possível retirar grampos e clipes",
                "Transformação em papel reciclado/ Reutilizar papelão como caixas organizadoras/ Montar com o papelão casinhas, carrinhos, pistas de rolamento/ Compostagem com papéis simples e sem química/ Cobrir com pedaços de papelão o solo do jardim para reter umidade e o crescimento de ervas daninhas");

        // 2 - Plástico
        instrucao(2, "VERMELHO",
                "Esvazie completamente embalagens, retirando o excesso de resíduos de alimentos e líquidos. Se necessário, enxágue rapidamente para evitar mau cheiro e contaminação e deixe os materiais secos. Garrafas PET podem ser comprimidas para diminuir o volume",
                "Garrafas PET podem virar novas embalagens/ Plásticos rígidos podem ser transformados em baldes e vasos/ Sacolas plásticas em boas condições podem ser reutilizadas para guardar novos produtos/ Reutilizar na fabricação de móveis e materiais de construção");

        // 3 - Vidro
        instrucao(3, "VERDE",
                "Esvazie garrafas e potes, retire tampas, separe materiais metálicos ou plásticos e se possível enxágue os recipientes. Embale cacos de vidro em papelão resistente ou recipiente rígido e sempre identifique claramente os materiais quebrados para evitar acidentes. Não misture espelhos, porcelanas, cristais e cerâmicas com vidro comum",
                "Fabricação de novas garrafas, potes, frascos e embalagens");

        // 4 - Metais
        instrucao(4, "AMARELO",
                "Esvazie latas e embalagens metálicas, retire restos de alimentos e líquidos e sempre quando necessário enxágue. Amasse latas de alumínio para reduzir o volume, se isso for seguro e não descarte objetos cortantes sem a proteção adequada",
                "Latas de alumínio ou de aço podem ser reutilizadas como organizadores (ex: porta-lápis)/ Pedaços de cobre ou aço podem virar puxadores para gavetas ou suportes para prateleiras");

        // 5 - Restos de alimentos/ Material Orgânico
        instrucao(5, "MARROM",
                "Separe restos de alimentos de materiais recicláveis, evite misturar plástico, vidro, metal e outros materiais não orgânicos. Armazene os resíduos em recipientes fechados para evitar odores e insetos e não descarte óleo de cozinha junto aos resíduos orgânicos",
                "Compostagem doméstica ou comunitária/ Produção de adubo orgânico e fertilizantes naturais");

        // 6 - Eletrônicos (E-lixo)
        instrucao(6, "LARANJA",
                "Não descarte aparelhos eletrônicos no lixo doméstico ou nas lixeiras convencionais. Se possível, encaminhe computadores, celulares, televisores, teclados e outros equipamentos para pontos de coleta específicos de lixo eletrônico e se possível apague dados pessoais e restaure as configurações de fábrica de celulares e computadores antes do descarte. Retire pilhas e baterias removíveis e encaminhe-as separadamente. Não desmonte equipamentos sem conhecimento técnico",
                "Metais como cobre, alumínio, ouro e prata podem ser recuperados/ Componentes eletrônicos, plásticos e outros materiais podem ser reaproveitados/ Doação de equipamentos ainda funcionais");

        // 7 - Pilhas e baterias
        instrucao(7, "LARANJA",
                "Nunca descarte pilhas e baterias no lixo comum ou diretamente no meio ambiente, armazene-as em local seco, protegido do calor e fora do alcance de crianças e animais. Proteja os terminais de baterias de lítio contra curto-circuitos, seguindo as orientações do fabricante. Baterias automotivas devem ser devolvidas a revendedores ou estabelecimentos especializados.",
                null);

        // 8 - Madeira
        instrucao(8, "PRETO",
                "Separe a madeira de outros tipos de resíduos e retire pregos, parafusos, dobradiças e peças metálicas quando possível. Desmonte móveis grandes para facilitar o transporte. Não descarte madeira em calçadas, terrenos baldios ou junto ao lixo doméstico e não queime madeira descartada, especialmente quando possuir tratamentos químicos",
                "Reaproveitamento na fabricação de móveis/ Produção de painéis de madeira reconstituída, como MDF e aglomerados, quando tecnicamente adequada/ Fabricação de objetos decorativos e artesanato/ Transformação de resíduos limpos em matéria-prima para novos produtos");

        // 9 - Lixo não reciclável
        instrucao(9, "CINZA",
                "Separe os rejeitos dos materiais recicláveis e orgânicos, descarte os resíduos em sacos resistentes e bem fechados. Evite misturar materiais perigosos, como pilhas, baterias, medicamentos e produtos químicos e não descarte resíduos em terrenos baldios, rios, bueiros ou vias públicas.",
                null);

        // 10 - Óleo de cozinha
        instrucao(10, "SEM COR ESPECÍFICA",
                "Aguarde o óleo esfriar completamente após a utilização, coe o óleo para retirar restos de alimentos e armazene em garrafas PET ou recipientes resistentes, bem fechados. Não misture óleo de cozinha com óleo de motor ou outros lubrificantes.",
                "Fabricação de sabão, detergentes e demais produtos de limpeza");

        // 11 - Lâmpadas
        instrucao(11, "LARANJA",
                "Não descarte lâmpadas fluorescentes ou de outros tipos que contenham substâncias perigosas no lixo comum. Armazene-as cuidadosamente para evitar quebras e vazamentos. Mantenha as lâmpadas em suas embalagens originais ou proteja-as com papelão. Encaminhe-as para pontos de coleta específicos, lojas de materiais elétricos ou estabelecimentos que realizam logística reversa. Lâmpadas quebradas devem ser manuseadas com cuidado e conforme as orientações de segurança locais.",
                "Recuperação de vidro, metais e outros componentes/ Tratamento adequado de substâncias perigosas presentes em determinados tipos de lâmpadas");

        // 12 - Medicamentos
        instrucao(12, "SEM COR ESPECÍFICA",
                "Não descarte medicamentos vencidos ou que não serão mais utilizados no lixo comum, na pia ou no vaso sanitário. Mantenha os medicamentos em suas embalagens e leve-os até farmácias, drogarias ou unidades de saúde que possuam pontos de coleta. Não reutilize medicamentos vencidos e evite retirar comprimidos de suas embalagens antes da entrega.",
                "Destinação por meio de sistemas especializados de coleta e tratamento de resíduos farmacêuticos/ Encaminhamento para tratamento e disposição final ambientalmente adequada");

        // 13 - Roupas e tecidos
        instrucao(13, "SEM COR ESPECÍFICA",
                "Separe roupas, calçados e tecidos que não serão mais utilizados. Peças limpas e em boas condições podem ser doadas ou encaminhadas para brechós e instituições sociais. Tecidos rasgados ou danificados devem ser separados de outros resíduos e encaminhados para pontos de coleta têxtil, quando disponíveis. Evite descartar roupas junto aos materiais recicláveis convencionais.",
                "Doação de roupas em boas condições/ Reutilização de tecidos para produzir panos de limpeza, bolsas e artesanato/ Transformação de fibras têxteis em novos tecidos e materiais de enchimento");

        // 14 - Pneus e borracha
        instrucao(14, "SEM COR ESPECÍFICA",
                "Não descarte pneus em terrenos baldios, rios, calçadas ou junto ao lixo doméstico. Armazene-os em local coberto e protegido da chuva para evitar o acúmulo de água e a proliferação de mosquitos. Encaminhe pneus usados para borracharias, revendedores ou pontos de coleta especializados que participem dos sistemas de logística reversa.",
                "Recuperação da borracha para fabricação de novos produtos/ Utilização de borracha triturada em pisos, tapetes e revestimentos/ Reaproveitamento em aplicações industriais e materiais para pavimentação");

        // 15 - Entulho e construção civil
        instrucao(15, "SEM COR ESPECÍFICA",
                "Separe os resíduos de construção civil de acordo com o tipo de material, como concreto, tijolos, cerâmicas, madeira e metais. Armazene-os em caçambas ou recipientes apropriados. Não descarte entulho em calçadas, terrenos baldios ou junto ao lixo doméstico. Encaminhe os materiais para ecopontos ou empresas licenciadas para coleta e transporte. Tintas, solventes e outros produtos químicos devem receber destinação específica.",
                "Britagem de concreto e tijolos para produção de agregados reciclados/ Reaproveitamento de madeira e metais/ Reutilização de telhas e tijolos em construções/ Transformação de resíduos minerais em materiais para pavimentação");

        // 16 - Podas e jardinagem
        instrucao(16, "MARROM",
                "Separe folhas, gramas, galhos, flores e outros resíduos provenientes de jardins e podas. Retire plásticos, vasos, arames e outros materiais que não sejam orgânicos. Galhos grandes devem ser separados e encaminhados para serviços de coleta de resíduos verdes ou ecopontos. Não misture resíduos de jardinagem com materiais recicláveis convencionais.",
                "Compostagem de folhas e restos vegetais/ Produção de adubo orgânico/ Trituração de galhos para produção de cobertura vegetal e compostagem/ Utilização de resíduos vegetais em processos de compostagem comunitária");

        // 17 - Aerossóis e embalagens pressurizadas
        instrucao(17, "LARANJA",
                "Não perfure, amasse, queime ou exponha latas de aerossol ao calor, pois podem conter gases inflamáveis e resíduos químicos. Não tente esvaziar embalagens por meio de perfurações. Mantenha-as longe de fontes de calor e encaminhe-as para pontos de coleta que aceitem esse tipo de resíduo. Verifique as orientações do fabricante e do serviço de coleta local.",
                "Recuperação do metal das embalagens após tratamento adequado/ Reciclagem do alumínio e do aço utilizados na fabricação das latas");

        // 18 - Óleo lubrificante e automotivo
        instrucao(18, "LARANJA",
                "Armazene o óleo lubrificante usado em recipiente resistente, fechado e identificado, evitando vazamentos. Não misture com óleo de cozinha, água ou outros produtos químicos. Nunca despeje o óleo em pias, ralos, bueiros, rios ou no solo. Encaminhe o material para oficinas, postos de troca de óleo ou estabelecimentos autorizados que realizem a coleta especializada.",
                "Re-refino do óleo lubrificante usado para produção de óleo básico reutilizável/ Recuperação de componentes e materiais por meio de processos industriais especializados");

        // 19 - Cerâmica e porcelana
        instrucao(19, "CINZA",
                "Separe peças de cerâmica e porcelana de garrafas e recipientes de vidro, pois possuem composição e processos de reciclagem diferentes. Embale pedaços quebrados em papelão ou recipiente resistente para evitar acidentes. Verifique se existem pontos de coleta ou iniciativas locais que aceitem esses materiais. Quando não houver possibilidade de reaproveitamento, encaminhe para a coleta de rejeitos ou destinação específica indicada pelo município.",
                "Reaproveitamento de fragmentos em mosaicos e artesanato/ Utilização de resíduos triturados em aplicações específicas da construção civil, quando tecnicamente permitido");

        // 20 - Embalagens longa vida
        instrucao(20, "AZUL",
                "Esvazie completamente as embalagens longa vida, como caixas de leite, sucos e molhos. Retire o excesso de líquidos e restos de alimentos e enxágue rapidamente quando necessário. Deixe escorrer e amasse as embalagens para reduzir o volume. Encaminhe para a coleta seletiva ou cooperativas que aceitem embalagens cartonadas.",
                "Recuperação das fibras de papel para fabricação de papel reciclado e papelão/ Recuperação das frações de plástico e alumínio para fabricação de novos produtos e materiais");


        // 21 - Cosméticos e produtos de beleza
        instrucao(21, "SEM COR ESPECÍFICA",
                "Esvazie os recipientes sempre que possível e separe as embalagens de acordo com o material, como plástico, vidro ou metal. Embalagens vazias e limpas podem ser encaminhadas para a coleta seletiva, conforme as regras locais. Produtos vencidos ou que ainda contenham resíduos devem ser encaminhados para pontos de coleta específicos ou programas de logística reversa. Não despeje cremes, loções ou produtos químicos diretamente em pias e ralos.",
                "Reutilização de frascos e potes para armazenamento de pequenos objetos/ Reciclagem de embalagens plásticas, metálicas e de vidro após separação e limpeza/ Participação em programas de logística reversa de cosméticos");

        // 22 - Esmaltes e removedores
        instrucao(22, "LARANJA",
                "Não despeje esmaltes, removedores ou outros produtos químicos em pias, vasos sanitários ou no solo. Não misture esses produtos com outros resíduos e mantenha as embalagens fechadas, longe de fontes de calor e fora do alcance de crianças e animais. Encaminhe os produtos e embalagens com resíduos para pontos de coleta que aceitem resíduos químicos ou perigosos. Não tente reutilizar embalagens que contenham restos de produtos.",
                "Tratamento especializado dos resíduos químicos/ Recuperação das embalagens metálicas ou de vidro após descontaminação por processos adequados");

        // 23 - Embalagens de produtos de limpeza
        instrucao(23, "VERMELHO",
                "Esvazie completamente frascos de detergente, desinfetante, amaciante e outros produtos de limpeza. Quando permitido pelo fabricante e pelo serviço de coleta, enxágue as embalagens para retirar resíduos e deixe-as secar. Mantenha as tampas separadas quando forem de materiais diferentes. Embalagens que contenham restos de produtos químicos perigosos devem ser encaminhadas para destinação específica e não devem ser misturadas aos recicláveis convencionais.",
                "Reciclagem de embalagens plásticas para fabricação de novos recipientes e utensílios/ Reutilização de embalagens adequadas para armazenamento de produtos compatíveis, sem uso alimentar");

        // 24 - Isopor (EPS)
        instrucao(24, "VERMELHO",
                "Retire restos de alimentos, etiquetas e outros materiais presos ao isopor. Limpe as embalagens quando necessário e mantenha-as secas. Separe bandejas, caixas térmicas e peças de EPS de outros materiais. Verifique se a cooperativa ou o serviço de coleta seletiva local aceita esse tipo de plástico, pois nem todos os municípios possuem coleta específica.",
                "Reciclagem do EPS para fabricação de novos produtos plásticos/ Transformação em rodapés, molduras, solados e outros materiais/ Reaproveitamento de peças limpas em embalagens e proteção de produtos");

        // 25 - CDs e DVDs
        instrucao(25, "SEM COR ESPECÍFICA",
                "Separe CDs, DVDs e mídias semelhantes de outros resíduos. Evite quebrar, queimar ou triturar os discos, pois podem liberar partículas e dificultar o reaproveitamento. Encaminhe-os para empresas ou pontos de coleta que aceitem mídias ópticas. Quando possível, remova capas e embalagens e separe-as conforme o material de fabricação.",
                "Recuperação do policarbonato utilizado na fabricação dos discos/ Reaproveitamento do material plástico em novos produtos após processamento industrial");

        // 26 - Cápsulas de café
        instrucao(26, "SEM COR ESPECÍFICA",
                "Separe as cápsulas de café utilizadas e verifique se o fabricante possui programa de logística reversa. Quando não houver programa específico, consulte a coleta local para verificar se o material é aceito. Cápsulas de alumínio e plástico devem ser separadas quando possível, retirando os resíduos de café. Não descarte cápsulas com restos de café junto aos materiais recicláveis sem verificar as orientações de coleta.",
                "Compostagem da borra de café, quando separada da cápsula/ Recuperação do alumínio e do plástico por programas especializados/ Reutilização de cápsulas em projetos artesanais");

        // 27 - Filtros de café
        instrucao(27, "MARROM",
                "Separe os filtros de papel utilizados e a borra de café dos materiais recicláveis. Retire grampos, plásticos e outros materiais que não sejam compostáveis. Encaminhe os resíduos para composteiras domésticas ou pontos de coleta de resíduos orgânicos. Evite misturar filtros com produtos químicos ou outros contaminantes.",
                "Compostagem da borra de café e dos filtros de papel sem revestimentos sintéticos/ Produção de adubo orgânico para jardins e hortas");

        // 28 - Cartuchos e toners de impressora
        instrucao(28, "LARANJA",
                "Retire os cartuchos e toners da impressora com cuidado para evitar vazamentos de tinta ou pó. Mantenha-os em suas embalagens originais ou em sacos fechados e não tente desmontar os componentes. Encaminhe-os para pontos de coleta de fabricantes, lojas de informática ou estabelecimentos que realizem logística reversa.",
                "Recondicionamento e recarga de cartuchos e toners/ Recuperação de plásticos, metais e componentes internos/ Reutilização de peças na fabricação de novos cartuchos");

        // 29 - Extintores de incêndio
        instrucao(29, "LARANJA",
                "Não descarte extintores no lixo comum e nunca tente desmontar, perfurar ou esvaziar o equipamento por conta própria. Mantenha o extintor em local seguro e encaminhe-o para empresas especializadas, fabricantes ou prestadores de serviços de manutenção e recarga. Extintores vencidos, danificados ou sem utilização devem receber tratamento e destinação adequados conforme o tipo de agente extintor e as normas de segurança.",
                "Recondicionamento e recarga de extintores que ainda possam ser utilizados/ Recuperação de componentes metálicos e reaproveitamento de peças após avaliação técnica");

        // 30 - Colchões
        instrucao(30, "SEM COR ESPECÍFICA",
                "Não descarte colchões em calçadas, terrenos baldios ou junto ao lixo doméstico convencional. Se estiverem em boas condições, priorize a doação ou reutilização. Colchões danificados devem ser encaminhados para ecopontos, serviços de coleta de resíduos volumosos ou empresas especializadas. Sempre que possível, separe os componentes conforme os materiais e as orientações do local de recebimento.",
                "Reaproveitamento de espumas para fabricação de enchimentos e estofados/ Recuperação de molas e estruturas metálicas/ Reutilização de tecidos em novos produtos e materiais");


        // lixos: (nome, descrição, id da categoria, id da instrução, úmido?, palavras-chave)
        // 1 - Papel e papelão
        lixo("Papel e papelão",
                "Folhas de papel e jornais, revistas e folhetos, caixas de papelão, cadernos e envelopes",
                2, 1, false,
                "papel, papelão, caixa, caixa de papelão, jornal, revista, folheto, panfleto, caderno, envelope, folha de papel, sulfite, cartolina, livro");

        // 2 - Plástico
        lixo("Plástico",
                "Garrafas PET, sacolas plásticas, potes e embalagens, copos descartáveis, canudos e tampas",
                2, 2, false,
                "plástico, pet, garrafa pet, garrafa, garrafinha, sacola, sacolinha, saco, saquinho, pote, embalagem, copo descartável, copo, canudo, tampa, refrigerante, frasco, detergente, shampoo, margarina, balde, bandeja");

        // 3 - Vidro
        lixo("Vidro",
                "Garrafas, potes de conserva e de alimentos, frascos de perfume, cacos de vidro",
                2, 3, false,
                "vidro, garrafa de vidro, garrafa, pote de vidro, pote, conserva, frasco, perfume, caco, cacos de vidro, cerveja, garrafa de cerveja, long neck, vinho, copo de vidro");

        // 4 - Metais
        lixo("Metais",
                "Latas de alumínio, aço, tampas metálicas, panelas, fios, peças, sucatas",
                2, 4, false,
                "metal, metais, lata, latinha, alumínio, aço, tampa de metal, panela, fio, sucata, lata de refrigerante, lata de cerveja, lata de conserva, lata de atum, arame");

        // 5 - Restos de alimentos/ Material Orgânico
        lixo("Restos de alimentos/ Material Orgânico",
                "Restos de comida, cascas de frutas e verduras, borra de café, casca de ovos, folhas e galhos",
                1, 5, true,
                "comida, restos de comida, sobra, sobras, casca, cascas, fruta, verdura, legume, borra de café, café, ovo, casca de ovo, folha, galho, orgânico, alimento, comida estragada, erva-mate");

        // 6 - Eletrônicos (E-lixo)
        lixo("Eletrônicos (E-lixo)",
                "Computadores, notebooks, celulares, teclados, mouses, monitores, cabos, carregadores",
                3, 6, false,
                "eletrônico, eletrônicos, celular, telefone, computador, notebook, teclado, mouse, monitor, tela, cabo, carregador, fone, fone de ouvido, tv, televisão, controle remoto, impressora, tablet, eletrodoméstico, aparelho");

        // 7 - Pilhas e baterias
        lixo("Pilhas e baterias",
                "Pilhas AA e AAA e baterias",
                3, 7, false,
                "pilha, pilhas, bateria, baterias, pilha aa, pilha aaa, bateria de celular, bateria de notebook, pilha recarregável, bateria de carro");

        // 8 - Madeira
        lixo("Madeira",
                "Móveis velhos, pallets, tábuas, ripas, sobras de madeira, caixas",
                2, 8, false,
                "madeira, móvel, móveis, pallet, palete, tábua, ripa, caixote, compensado, mdf, armário, cadeira, mesa, guarda-roupa, sobra de madeira");

        // 9 - Lixo não reciclável
        lixo("Lixo não reciclável",
                "Papel higiênico usado, guardanapos sujos, fraldas, absorventes, fitas, etiquetas adesivas",
                4, 9, true,
                "rejeito, não reciclável, higiênico, guardanapo sujo, fralda, fraldas, absorvente, fita, etiqueta, adesivo, cotonete, algodão, esponja, bituca, cigarro, cabelo, curativo");

        // 10 - Óleo de cozinha
        lixo("Óleo de cozinha",
                "Óleo de cozinha comum utilizado para cozinhar",
                2, 10, true,
                "óleo, óleo de cozinha, óleo de fritura, óleo usado, gordura, gordura de fritura, azeite, óleo frito");

        // 11 - Lâmpadas
        lixo("Lâmpadas",
                "Lâmpadas fluorescentes, LED, incandescentes e halógenas",
                3, 11, false,
                "lâmpada, lâmpadas, lampada, lampadas, fluorescente, lâmpada fluorescente, lampada fluorescente, led, lâmpada led, lampada led, incandescente, halógena, halogena, luz, iluminação");

        // 12 - Medicamentos
        lixo("Medicamentos",
                "Remédios vencidos, comprimidos, cápsulas, xaropes, pomadas e medicamentos não utilizados",
                3, 12, false,
                "medicamento, medicamentos, remédio, remedio, remédios, remedios, comprimido, comprimidos, cápsula, capsula, xarope, pomada, antibiótico, antibiotico, remédio vencido, medicamento vencido");

        // 13 - Roupas e tecidos
        lixo("Roupas e tecidos",
                "Roupas usadas, calçados, tecidos, toalhas, lençóis, cortinas e retalhos",
                3, 13, false,
                "roupa, roupas, tecido, tecidos, camiseta, camisa, calça, calcas, bermuda, vestido, saia, meia, meias, sapato, sapatos, tênis, tenis, toalha, lençol, lencol, cortina, retalho, pano, cobertor");

        // 14 - Pneus e borracha
        lixo("Pneus e borracha",
                "Pneus usados, câmaras de ar, mangueiras e objetos de borracha",
                3, 14, false,
                "pneu, pneus, borracha, câmara de ar, camara de ar, mangueira, tapete de borracha, sola de sapato, borracha automotiva");

        // 15 - Entulho e construção civil
        lixo("Entulho e construção civil",
                "Tijolos, concreto, cimento, telhas, azulejos, cerâmicas, pedras e restos de obras",
                3, 15, false,
                "entulho, construção, construcao, obra, obras, tijolo, tijolos, concreto, cimento, telha, telhas, azulejo, azulejos, pedra, pedras, areia, argamassa, reboco, gesso, piso, ladrilho");

        // 16 - Podas e jardinagem
        lixo("Podas e jardinagem",
                "Folhas secas, grama cortada, flores, galhos, troncos pequenos e restos de jardinagem",
                1, 16, true,
                "poda, podas, jardinagem, jardim, folha seca, folhas secas, grama, grama cortada, flores, flor, galho, galhos, tronco, troncos, mato, capim, plantas, planta");

        // 17 - Aerossóis
        lixo("Aerossóis e embalagens pressurizadas",
                "Latas de desodorante aerosol, inseticidas, sprays, tintas em spray e outras embalagens pressurizadas",
                3, 17, false,
                "aerossol, aerosol, spray, desodorante aerosol, desodorante spray, inseticida, lata de spray, tinta spray, embalagem pressurizada, repelente aerosol");

        // 18 - Óleo lubrificante
        lixo("Óleo lubrificante e automotivo",
                "Óleo de motor usado, óleo lubrificante, graxa e resíduos de lubrificação automotiva",
                3, 18, true,
                "óleo lubrificante, oleo lubrificante, óleo de motor, oleo de motor, óleo automotivo, oleo automotivo, graxa, lubrificante, óleo usado de carro, oleo usado de carro");

        // 19 - Cerâmica e porcelana
        lixo("Cerâmica e porcelana",
                "Pratos quebrados, xícaras, vasos, azulejos, porcelanas e fragmentos de cerâmica",
                4, 19, false,
                "cerâmica, ceramica, porcelana, prato quebrado, prato, xícara, xicara, caneca, vaso de cerâmica, azulejo, louça, louça quebrada, louca, louca quebrada, porcelanato");

        // 20 - Embalagens longa vida
        lixo("Embalagens longa vida",
                "Caixas de leite, sucos, molhos, creme de leite e outras embalagens cartonadas",
                2, 20, false,
                "longa vida, embalagem longa vida, caixa de leite, caixa de suco, caixa de molho, leite, suco, creme de leite, embalagem cartonada, tetra pak, tetrapak, caixa tetra pak");


        // 21 - Cosméticos e produtos de beleza
        lixo("Cosméticos e produtos de beleza",
                "Frascos de cremes, loções, maquiagens, perfumes, bases e embalagens de produtos de beleza",
                3, 21, false,
                "cosmético, cosmetico, cosméticos, cosmeticos, maquiagem, maquiagens, creme, cremes, loção, locao, loção hidratante, hidratante, base, pó compacto, po compacto, perfume, perfumes, rímel, rimel, batom, gloss, protetor solar, delineador");

        // 22 - Esmaltes e removedores
        lixo("Esmaltes e removedores",
                "Esmaltes de unha, removedores de esmalte, acetona e embalagens com resíduos desses produtos",
                3, 22, false,
                "esmalte, esmaltes, acetona, removedor, removedor de esmalte, removedores, unha, unhas, esmalte vencido, esmalte seco, produto químico");

        // 23 - Embalagens de produtos de limpeza
        lixo("Embalagens de produtos de limpeza",
                "Frascos de detergente, desinfetante, amaciante, água sanitária e embalagens de sabão líquido",
                2, 23, false,
                "embalagem de limpeza, produto de limpeza, detergente, desinfetante, amaciante, água sanitária, agua sanitaria, sabão líquido, sabao liquido, frasco de limpeza, limpa vidro, desengordurante, multiuso, amaciante de roupas");

        // 24 - Isopor (EPS)
        lixo("Isopor (EPS)",
                "Bandejas de alimentos, caixas térmicas, embalagens protetoras e peças de poliestireno expandido",
                2, 24, false,
                "isopor, eps, bandeja de isopor, caixa de isopor, caixa térmica, caixa termica, embalagem de isopor, prato de isopor, copo de isopor, proteção de embalagem, poliestireno expandido");

        // 25 - CDs e DVDs
        lixo("CDs e DVDs",
                "Discos de CD, DVD, mídias ópticas antigas e seus estojos",
                3, 25, false,
                "cd, cds, dvd, dvds, disco, discos, mídia, midia, mídia óptica, midia optica, disco de música, disco de musica, disco de filme, mídia antiga, estojo de cd");

        // 26 - Cápsulas de café
        lixo("Cápsulas de café",
                "Cápsulas de café utilizadas, fabricadas em alumínio, plástico ou materiais compostos",
                3, 26, false,
                "cápsula de café, capsula de cafe, cápsulas, capsulas, cápsula, capsula, nespresso, dolce gusto, tres corações, tres coracoes, cápsula usada, capsula usada");

        // 27 - Filtros de café
        lixo("Filtros de café",
                "Filtros de papel utilizados no preparo de café e borra de café",
                1, 27, true,
                "filtro de café, filtro de cafe, filtros de café, filtros de cafe, papel de café, papel de cafe, borra, borra de café, borra de cafe, pó de café usado, po de cafe usado");

        // 28 - Cartuchos e toners de impressora
        lixo("Cartuchos e toners de impressora",
                "Cartuchos de tinta, toners, reservatórios de tinta e componentes de impressoras",
                3, 28, false,
                "cartucho, cartuchos, toner, toners, tinta de impressora, cartucho de tinta, cartucho vazio, impressora, reservatório de tinta, reservatorio de tinta, refil de tinta, tambor de impressão, tambor de impressao");

        // 29 - Extintores de incêndio
        lixo("Extintores de incêndio",
                "Extintores vencidos, danificados, descarregados ou sem possibilidade de reutilização",
                3, 29, false,
                "extintor, extintores, extintor de incêndio, extintor de incendio, extintor vencido, extintor vazio, extintor descarregado, cilindro extintor");

        // 30 - Colchões
        lixo("Colchões",
                "Colchões usados, colchões danificados, espumas, molas e revestimentos de colchões",
                3, 30, false,
                "colchão, colchao, colchões, colchoes, colchão velho, colchao velho, colchão usado, colchao usado, espuma, espuma de colchão, espuma de colchao, mola, molas, colchão de casal, colchão de solteiro");

    }

    private void categoria(int idOriginal, String descricao, String tipoDeLixo) {
        CategoriaLixo c = new CategoriaLixo();
        c.setDescricao(descricao);
        c.setTipo_de_lixo(tipoDeLixo);
        categoriasPorId.put(idOriginal, categorias.save(c));
    }

    private void instrucao(int idOriginal, String cor, String instrucao, String sugestaoReciclagem) {
        InstrucaoDescarte i = new InstrucaoDescarte();
        i.setCorLixo(cor);
        i.setInstrucao(instrucao);
        i.setSugestaoReciclagem(sugestaoReciclagem);
        instrucoesPorId.put(idOriginal, instrucoes.save(i));
    }

    private void lixo(String nome, String descricao, int categoriaId, int instrucaoId,
                      Boolean umido, String palavrasChave) {
        Lixo l = new Lixo();
        l.setNome(nome);
        l.setDescricao(descricao);
        l.setCategoria(categoriasPorId.get(categoriaId));
        l.setInstrucaoDescarte(instrucoesPorId.get(instrucaoId));
        l.setUmido(umido);
        l.setPalavrasChave(palavrasChave);
        lixos.save(l);
    }

    // ---------------- ecopontos (CSV) ----------------

    private void carregarEcopontos() {
        if (pontos.count() > 0) return;

        ClassPathResource arquivo = new ClassPathResource("ecopontos.csv");
        if (!arquivo.exists()) return;

        try (BufferedReader leitor = new BufferedReader(
                new InputStreamReader(arquivo.getInputStream(), StandardCharsets.UTF_8))) {
            String linha;
            int numero = 0;
            Map<String, Integer> col = new HashMap<>();
            while ((linha = leitor.readLine()) != null) {
                numero++;
                if (linha.isBlank() || linha.startsWith("#")) continue;
                List<String> campos = dividir(linha);
                if (col.isEmpty()) { // primeira linha = cabeçalho
                    for (int i = 0; i < campos.size(); i++) {
                        col.put(campos.get(i).trim().toLowerCase(), i);
                    }
                    continue;
                }
                pontos.save(lerPonto(campos, col, numero));
            }
        } catch (IOException e) {
            throw new IllegalStateException("Não foi possível ler ecopontos.csv", e);
        }
    }

    // divide a linha por ';' respeitando campos entre aspas
    private List<String> dividir(String linha) {
        List<String> campos = new ArrayList<>();
        StringBuilder atual = new StringBuilder();
        boolean entreAspas = false;
        for (int i = 0; i < linha.length(); i++) {
            char ch = linha.charAt(i);
            if (ch == '"') {
                if (entreAspas && i + 1 < linha.length() && linha.charAt(i + 1) == '"') {
                    atual.append('"');
                    i++;
                } else {
                    entreAspas = !entreAspas;
                }
            } else if (ch == ';' && !entreAspas) {
                campos.add(atual.toString());
                atual.setLength(0);
            } else {
                atual.append(ch);
            }
        }
        campos.add(atual.toString());
        return campos;
    }

    private String campo(List<String> c, Map<String, Integer> col, String nome) {
        Integer i = col.get(nome);
        return (i == null || i >= c.size()) ? null : texto(c.get(i));
    }

    private PontoDescarte lerPonto(List<String> c, Map<String, Integer> col, int numero) {
        try {
            PontoDescarte p = new PontoDescarte();
            p.setNome(obrigatorio(campo(c, col, "nome"), "nome", numero));
            p.setDescricao(campo(c, col, "descricao"));
            p.setCidade(obrigatorio(campo(c, col, "cidade"), "cidade", numero));
            p.setRua(campo(c, col, "rua"));
            String num = campo(c, col, "num");
            p.setNum(num == null ? null : Integer.valueOf(num));
            p.setCep(campo(c, col, "cep"));
            p.setBairro(campo(c, col, "bairro"));
            String lat = campo(c, col, "latitude");
            p.setLatitude(lat == null ? null : Double.valueOf(lat.replace(',', '.')));
            String lon = campo(c, col, "longitude");
            p.setLongitude(lon == null ? null : Double.valueOf(lon.replace(',', '.')));
            String status = campo(c, col, "status");
            if (status != null) p.setStatus(status.toUpperCase());
            p.setHorario_funcionamento(campo(c, col, "horario_funcionamento"));
            return p;
        } catch (NumberFormatException e) {
            throw new IllegalStateException("ecopontos.csv, linha " + numero + ": número inválido (num, latitude ou longitude)", e);
        }
    }

    private String texto(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    private String obrigatorio(String valor, String campo, int numero) {
        String t = texto(valor);
        if (t == null) {
            throw new IllegalStateException("ecopontos.csv, linha " + numero + ": o campo '" + campo + "' é obrigatório");
        }
        return t;
    }
}
