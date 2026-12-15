package com.example.model

object SyllabusCatalog {
    val classesList: List<String> = listOf(
        "১ম শ্রেণি", "২য় শ্রেণি", "৩য় শ্রেণি", "৪র্থ শ্রেণি", "৫ম শ্রেণি",
        "৬ষ্ঠ শ্রেণি", "৭ম শ্রেণি", "৮ম শ্রেণি", "৯ম শ্রেণি", "১০ম শ্রেণি"
    )

    val jobExamsList: List<String> = listOf(
        "বিসিএস (BCS প্রিলিমিনারি)",
        "প্রাইমারি শিক্ষক নিয়োগ",
        "ব্যাংক জব (Bank Recruitment)",
        "এনটিআরসিএ (NTRCA শিক্ষক নিবন্ধন)"
    )

    fun subjectsFor(mode: ExamMode, classOrExam: String): List<String> = when (mode) {
        ExamMode.CLASS -> when (classOrExam) {
            "১ম শ্রেণি", "২য় শ্রেণি" -> listOf(
                "বাংলা", "ইংরেজি", "প্রাথমিক গণিত"
            )
            "৩য় শ্রেণি", "৪র্থ শ্রেণি", "৫ম শ্রেণি" -> listOf(
                "বাংলা", "ইংরেজি", "প্রাথমিক গণিত", "প্রাথমিক বিজ্ঞান",
                "বাংলাদেশ ও বিশ্বপরিচয়", "ধর্ম ও নৈতিক শিক্ষা"
            )
            "৬ষ্ঠ শ্রেণি", "৭ম শ্রেণি", "৮ম শ্রেণি" -> listOf(
                "বাংলা", "ইংরেজি", "গণিত", "বিজ্ঞান",
                "বাংলাদেশ ও বিশ্বপরিচয়", "তথ্য ও যোগাযোগ প্রযুক্তি", "ধর্ম ও নৈতিক শিক্ষা"
            )
            else -> listOf(
                "বাংলা ১ম ও ২য় পত্র", "ইংরেজি", "সাধারণ গণিত", "উচ্চতর গণিত",
                "পদার্থবিজ্ঞান", "রসায়ন", "জীববিজ্ঞান", "তথ্য ও যোগাযোগ প্রযুক্তি",
                "বাংলাদেশ ও বিশ্বপরিচয়", "হিসাববিজ্ঞান"
            )
        }

        ExamMode.JOB -> when {
            classOrExam.contains("বিসিএস") -> listOf(
                "সমন্বিত (সকল বিষয়)",
                "বাংলা ভাষা ও সাহিত্য",
                "English Language & Literature",
                "বাংলাদেশ বিষয়াবলি",
                "আন্তর্জাতিক বিষয়াবলি",
                "গাণিতিক যুক্তি ও মানসিক দক্ষতা",
                "সাধারণ বিজ্ঞান ও কম্পিউটার",
                "ভূগোল, পরিবেশ ও নৈতিকতা"
            )
            classOrExam.contains("প্রাইমারি") -> listOf(
                "সমন্বিত (সকল বিষয়)",
                "বাংলা",
                "ইংরেজি",
                "গণিত",
                "সাধারণ জ্ঞান ও বিজ্ঞান"
            )
            classOrExam.contains("ব্যাংক") -> listOf(
                "সমন্বিত (সকল বিষয়)",
                "Bangla & General Knowledge",
                "English Proficiency",
                "Quantitative Aptitude (Math)",
                "Analytical Ability & Computer"
            )
            else -> listOf(
                "সমন্বিত (সকল বিষয়)",
                "বাংলা",
                "ইংরেজি",
                "সাধারণ গণিত",
                "সাধারণ জ্ঞান (বাংলাদেশ ও আন্তর্জাতিক)"
            )
        }
    }

    fun topicsFor(mode: ExamMode, classOrExam: String, subject: String): List<String> {
        if (mode == ExamMode.JOB) {
            return when {
                subject.contains("বাংলা") -> listOf(
                    "ধ্বনি, বর্ণ ও সন্ধি", "সমাস ও প্রকৃতি-প্রত্যয়", "কারক ও বিভক্তি",
                    "সমার্থক ও বিপরীত শব্দ", "বাগধারা ও এক কথায় প্রকাশ", "প্রাচীন ও মধ্যযুগ",
                    "আধুনিক বাংলা সাহিত্য ও রবীন্দ্র-নজরুল"
                )
                subject.contains("English") || subject.contains("ইংরেজি") -> listOf(
                    "Parts of Speech & Determiners", "Tense, Voice & Narration",
                    "Right Form of Verbs & Conditionals", "Prepositions & Idioms",
                    "Synonyms, Antonyms & Analogy", "Correction & Literature"
                )
                subject.contains("বাংলাদেশ") -> listOf(
                    "প্রাচীন বাংলার ইতিহাস ও ঐতিহ্য", "ভাষা আন্দোলন ও মুক্তিযুদ্ধ",
                    "বাংলাদেশের সংবিধান ও প্রশাসন", "অর্থনীতি, বাজেট ও কৃষি", "নদ-নদী ও ভৌগোলিক অবস্থান"
                )
                subject.contains("আন্তর্জাতিক") -> listOf(
                    "জাতিসংঘ ও আন্তর্জাতিক সংস্থা", "বৈশ্বিক রাজনীতি ও চুক্তি",
                    "বিশ্ব ইতিহাস ও সভ্যতা", "সাম্প্রতিক বিশ্ব ও খেলাধুলা"
                )
                subject.contains("গণিত") || subject.contains("Math") || subject.contains("গাণিতিক") -> listOf(
                    "সংখ্যা, ভগ্নাংশ ও ল.সা.গু/গ.সা.গু", "শতকরা, লাভ-ক্ষতি ও সুদকষা",
                    "অনুপাত, সমানুপাত ও গড়", "বীজগাণিতিক রাশি ও সূচক",
                    "রেখা, কোণ, ত্রিভুজ ও বৃত্ত", "বিন্যাস, সমাবেশ ও সম্ভাব্যতা"
                )
                subject.contains("বিজ্ঞান") || subject.contains("কম্পিউটার") || subject.contains("Computer") -> listOf(
                    "ভৌত বিজ্ঞান ও আলো-তাপ", "রসায়ন ও দৈনন্দিন বিজ্ঞান",
                    "মানবদেহ, খাদ্য ও পুষ্টি", "কম্পিউটার হার্ডওয়্যার ও সফটওয়্যার", "ইন্টারনেট ও নেটওয়ার্কিং"
                )
                else -> listOf(
                    "বাংলা ব্যাকরণ ও সাহিত্য", "English Grammar", "গাণিতিক যুক্তি",
                    "বাংলাদেশ বিষয়াবলি", "আন্তর্জাতিক ও সাধারণ বিজ্ঞান"
                )
            }
        }

        // Class 1-10 topics
        return when {
            subject.contains("বাংলা") -> listOf(
                "গদ্য ও পাঠ পরিচিতি", "কবিতা ও মূলভাব", "ভাষা, ধ্বনি ও শব্দ",
                "সন্ধি, সমাস ও কারক", "বাক্য প্রকরণ ও বিরামচিহ্ন", "সারাংশ ও ভাবসম্প্রসারণ"
            )
            subject.contains("ইংরেজি") -> listOf(
                "Seen Comprehension & Vocabulary", "Parts of Speech & Articles",
                "Tense & Right Form of Verbs", "Changing Sentences (Voice/Narration)",
                "Paragraph & Letter Writing"
            )
            subject.contains("গণিত") -> listOf(
                "সংখ্যা ও মৌলিক প্রক্রিয়া", "ভগ্নাংশ ও দশমিক", "শতকরা ও লাভ-ক্ষতি",
                "বীজগাণিতিক রাশি ও উৎপাদক", "সমীকরণ ও সূচক", "জ্যামিতি ও পরিমিতি", "পরিসংখ্যান"
            )
            subject.contains("বিজ্ঞান") || subject.contains("পদার্থ") || subject.contains("রসায়ন") || subject.contains("জীব") -> listOf(
                "জীবজগৎ ও কোষ", "খাদ্য, পুষ্টি ও পরিপাক", "বল, গতি ও শক্তি",
                "পদার্থের গঠন ও রাসায়নিক বিক্রিয়া", "আলো, শব্দ ও তড়িৎ", "পরিবেশ ও জলবায়ু"
            )
            subject.contains("তথ্য") -> listOf(
                "তথ্য ও যোগাযোগ প্রযুক্তির গুরুত্ব", "কম্পিউটার যন্ত্রপাতি ও সফটওয়্যার",
                "ইন্টারনেট ও নিরাপদ ব্যবহার", "স্প্রেডশিট ও ডাটাবেজ"
            )
            else -> listOf(
                "১ম অধ্যায় (মৌলিক ধারণা)", "২য় অধ্যায় (গুরুত্বপূর্ণ বিষয়)",
                "৩য় অধ্যায় (প্রয়োগ ও বিশ্লেষণ)", "অর্ধ-বার্ষিক সম্পূর্ণ সিলেবাস", "বার্ষিক পূর্ণাঙ্গ সিলেবাস"
            )
        }
    }

    fun defaultSectionsFor(mode: ExamMode, classOrExam: String): List<SectionBlueprint> = when (mode) {
        ExamMode.JOB -> listOf(
            SectionBlueprint(questionType = QuestionType.MCQ, questionCount = 20, marksPerQuestion = 1.0, pageBreakBefore = false)
        )
        ExamMode.CLASS -> when (classOrExam) {
            "১ম শ্রেণি", "২য় শ্রেণি", "৩য় শ্রেণি", "৪র্থ শ্রেণি", "৫ম শ্রেণি" -> listOf(
                SectionBlueprint(questionType = QuestionType.MCQ, questionCount = 10, marksPerQuestion = 1.0, pageBreakBefore = false),
                SectionBlueprint(questionType = QuestionType.SHORT, questionCount = 5, marksPerQuestion = 2.0, pageBreakBefore = false),
                SectionBlueprint(questionType = QuestionType.BROAD, questionCount = 3, marksPerQuestion = 10.0, pageBreakBefore = true)
            )
            else -> listOf(
                SectionBlueprint(questionType = QuestionType.MCQ, questionCount = 15, marksPerQuestion = 1.0, pageBreakBefore = false),
                SectionBlueprint(questionType = QuestionType.SHORT, questionCount = 5, marksPerQuestion = 2.0, pageBreakBefore = false),
                SectionBlueprint(questionType = QuestionType.CREATIVE, questionCount = 3, marksPerQuestion = 10.0, pageBreakBefore = true)
            )
        }
    }
}
