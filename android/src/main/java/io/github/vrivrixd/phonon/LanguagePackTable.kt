package io.github.vrivrixd.phonon

// Written by scripts/verify-language-packs.py's output, after it checked every file of every pack
// against Gradium's on Hugging Face. The app downloads only files with these hashes.
internal val PACKS: List<Triple<String, String, PackInfo>> = listOf(
    Triple("ar", "ar", PackInfo("ffa63f9eb6c6b9aeefd621bb8b0d2e3daa4c26d27fafeae54f62c798849a2ae2", 105007720L, listOf("Ammar", "Asma", "Bilal", "Suhaib", "Tala", "Zainab"))),
    Triple("fi", "fi-FI", PackInfo("4e3c27dc9849b5849af4609ab0e31bc3b389d064cfac6c34b45c866ccef754d2", 104755239L, listOf("Aino", "Emmi", "Juha", "Petri", "Sami"))),
    Triple("hi", "hi-IN", PackInfo("28e2d464bd29b8da21355158048a3c16186f3f40de78b5a0cc1af94f71dcc76d", 105004256L, listOf("Aditya", "Neha", "Priya", "Rahul", "Shreya", "Siddharth"))),
    Triple("it", "it-IT", PackInfo("71f14e2eef76833c97525aa16ccf06afe7dd541e507aeb126d42768bbcd79336", 104829570L, listOf("Corrado", "Francesca", "Giulia", "Luca", "Martina", "Matteo"))),
    Triple("ja", "ja-JP", PackInfo("df8744099cdb01569e80cb9bf37afe557b934ca4ee10ca7f5d66e6443701f7d2", 104985227L, listOf("Haruka", "Haruto", "Kenji", "Rina", "Takumi", "Yui"))),
    Triple("ko", "ko-KR", PackInfo("11c3a4e13e67b3e6bb0a79849d54421eee3ebb4aa48295443b7663c34180dd0f", 104990532L, listOf("Hyesun", "Hyunwoo", "Jinwoo", "Kyungmin", "Mijin", "Yerin"))),
    Triple("nl", "nl-NL", PackInfo("bf954884f1149aa8a9834a888be7834e9a4a5f066b350fcedf7cf920abb46fe7", 104916131L, listOf("Annemiek", "Eva", "Ingrid", "Maarten", "Rutger", "Thijs"))),
    Triple("no", "nb-NO", PackInfo("f4c4f50003ce893b8a3e6bcb2d226d9e5424bbdbd063873927fd897c74288940", 104745431L, listOf("Eirik", "Hanne", "Kjetil", "Marte", "Morten"))),
    Triple("pl", "pl-PL", PackInfo("6c9638c57c7ffd0a27f4bbf9b4882170c95eddab205ba038933aea9b5255ba83", 104999166L, listOf("Karolina", "Marta", "Michał", "Natalia", "Paweł", "Łukasz"))),
    Triple("sv", "sv-SE", PackInfo("e8b6f8cc672672e957573a95bffe0a0cacf673aa83dbe083c8ed5da28fdf3cd7", 104998197L, listOf("Fredrik", "Gustav", "Lovisa", "Maja", "Mattias", "Saga"))),
)
