"""Speaking prompts by band tier (original prompts in the IELTS style).

(key, tier, part, topic, title, prompt). Parts 1 and 2 use the personal KG topics, Part 3 the social ones.
"""

NEW = [
    # ---- below 4.0: short questions about yourself, a simple cue card, a direct Part 3 question
    ("s_b0_home", "B0", "QT_S_PART1", "TOPIC_HOMETOWN", "Your Home",
     "Do you live in a house or a flat? Do you like it?"),
    ("s_b0_free_time", "B0", "QT_S_PART1", "TOPIC_HOBBIES", "Free Time",
     "What do you like to do in your free time?"),
    ("s_b0_family_member", "B0", "QT_S_PART2", "TOPIC_PEOPLE", "A Family Member",
     "Describe a person in your family. You should say: who this person is, what he or she looks like, what "
     "you do together, and explain why you like this person."),
    ("s_b0_big_families", "B0", "QT_S_PART3", "TOPIC_SOCIETY", "Families",
     "Do people in your country usually live with their parents?"),

    # ---- 4.0-5.0: familiar topics, reasons and examples
    ("s_b1_music", "B1", "QT_S_PART1", "TOPIC_HOBBIES", "Music",
     "What kind of music do you like, and when do you usually listen to it?"),
    ("s_b1_transport", "B1", "QT_S_PART1", "TOPIC_TRAVEL", "Getting Around",
     "How do you usually travel to school or work, and why?"),
    ("s_b1_favourite_place", "B1", "QT_S_PART2", "TOPIC_TRAVEL", "A Place You Like to Visit",
     "Describe a place in your town that you like to visit. You should say: where it is, how often you go "
     "there, what you do there, and explain why you like it."),
    ("s_b1_learning_english", "B1", "QT_S_PART3", "TOPIC_EDUCATION", "Learning English",
     "Why do many parents want their children to learn English?"),

    # ---- 5.5-6.0: Part 3 questions that compare, explain causes or look ahead
    ("s_b2_friends", "B2", "QT_S_PART1", "TOPIC_PEOPLE", "Friends",
     "Do you prefer spending your free time with friends or on your own? Why?"),
    ("s_b2_new_skill", "B2", "QT_S_PART2", "TOPIC_HOBBIES", "A Skill to Learn",
     "Describe a skill that you would like to learn in the future. You should say: what the skill is, how you "
     "would learn it, how long it would take, and explain why you want to learn it."),
    ("s_b2_communication", "B2", "QT_S_PART3", "TOPIC_TECHNOLOGY", "Technology and Communication",
     "How has technology changed the way people communicate compared with twenty years ago?"),
    ("s_b2_changing_jobs", "B2", "QT_S_PART3", "TOPIC_WORK", "Changing Jobs",
     "Why do some people change jobs often, and will this become more common in the future?"),

    # ---- 6.5-7.0: society, reasons and predictions
    ("s_b3_hometown_change", "B3", "QT_S_PART1", "TOPIC_HOMETOWN", "Changes in Your Hometown",
     "How has your hometown changed in recent years, and do you think the changes are good?"),
    ("s_b3_influential_person", "B3", "QT_S_PART2", "TOPIC_PEOPLE", "An Influential Person",
     "Describe a person who has had an important influence on your studies or career. You should say: who "
     "this person is, how you know him or her, what he or she did, and explain how this person influenced "
     "you."),
    ("s_b3_environment_attitude", "B3", "QT_S_PART3", "TOPIC_ENVIRONMENT", "Attitudes to the Environment",
     "Why do some people not care about environmental problems, and what could change their attitude?"),
    ("s_b3_healthy_lifestyle", "B3", "QT_S_PART3", "TOPIC_HEALTH", "Healthy Lifestyles",
     "Compared with the past, do people today have healthier lifestyles? Why or why not?"),

    # ---- 7.5+: evaluating and imagining
    ("s_b4_changed_place", "B4", "QT_S_PART2", "TOPIC_TRAVEL", "A Place That Has Changed",
     "Describe a place you know that has changed a great deal over the years. You should say: where it is, "
     "what it was like before, how it has changed, and explain whether you think the changes have been "
     "positive overall."),
    ("s_b4_global_culture", "B4", "QT_S_PART3", "TOPIC_GLOBALISATION", "Globalisation and Culture",
     "To what extent is globalisation making cultures around the world more similar, and is this something we "
     "should worry about?"),
    ("s_b4_no_prisons", "B4", "QT_S_PART3", "TOPIC_CRIME", "Alternatives to Prison",
     "Imagine a society without prisons. How might it deal with people who break the law, and would it be "
     "safer or less safe?"),
    ("s_b4_old_age", "B4", "QT_S_PART3", "TOPIC_SOCIETY", "Care in Old Age",
     "To what extent should governments, rather than families, be responsible for looking after people in old "
     "age?"),
]

# Prompts already in the database (V12): tier only, the topic is set by V24
EXISTING = {
    "40000000-0000-0000-0000-000000004001": "B1",  # Part 1 hometown: where and what you like
    "40000000-0000-0000-0000-000000004002": "B2",  # Part 2 a memorable trip
    "40000000-0000-0000-0000-000000004003": "B3",  # Part 3 tourism and local culture
}
