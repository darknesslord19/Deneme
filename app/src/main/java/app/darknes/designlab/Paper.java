package app.darknes.designlab;

/** Real paper sizes in millimetres. */
final class Paper {
    static final String[] GROUPS = {"A serisi", "B serisi", "Zarf", "ABD", "Fotoğraf", "Kart", "Afiş", "Özel"};
    static final String[][] ALL = {
            {"A0:841:1189", "A1:594:841", "A2:420:594", "A3:297:420", "A4:210:297", "A5:148:210", "A6:105:148", "A7:74:105", "A8:52:74"},
            {"B0:1000:1414", "B1:707:1000", "B2:500:707", "B3:353:500", "B4:250:353", "B5:176:250", "B6:125:176", "B7:88:125"},
            {"C3:324:458", "C4:229:324", "C5:162:229", "C6:114:162", "DL:110:220"},
            {"Letter:216:279", "Legal:216:356", "Tabloid:279:432", "Executive:184:267", "Half Letter:140:216"},
            {"9×13:89:127", "10×15:102:152", "13×18:127:178", "15×21:152:213", "20×25:203:254", "30×40:300:400"},
            {"Kartvizit:55:85", "Kartvizit ABD:51:89", "Davetiye:120:170", "Uzun davetiye:100:210", "Kartpostal:105:148", "Yaka kartı:90:120"},
            {"35×50:350:500", "50×70:500:700", "70×100:700:1000", "Roll-up:850:2000"},
            {}};
}
