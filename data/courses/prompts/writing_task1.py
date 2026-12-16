"""Writing Task 1 prompts by band tier (original data, in the IELTS style).

(key, tier, task, topic, intro, chart). `intro` completes "The ... below shows ..."; `chart` is stored in
exercises.content.chart, drawn by the frontend and written out as text for the grader.

Chart shapes:
  bar / line: {"type", "title", "unit", "categories": [...], "series": [{"name", "values": [...]}]}
  pie:        {"type", "title", "unit": "%", "pies": [{"label", "slices": [{"name", "value"}]}]}
  table:      {"type", "title", "unit", "columns": [...], "rows": [{"label", "values": [...]}]}
  process:    {"type", "title", "steps": [...]}
  map:        {"type", "title", "maps": [{"label", "features": [...]}]}
  mixed:      {"type", "title", "parts": [chart, chart]}
"""


def bar(title, unit, categories, *series):
    return {"type": "bar", "title": title, "unit": unit, "categories": categories,
            "series": [{"name": n, "values": v} for n, v in series]}


def line(title, unit, categories, *series):
    return {"type": "line", "title": title, "unit": unit, "categories": categories,
            "series": [{"name": n, "values": v} for n, v in series]}


def pie(title, *pies):
    return {"type": "pie", "title": title, "unit": "%",
            "pies": [{"label": label, "slices": [{"name": n, "value": v} for n, v in slices]}
                     for label, slices in pies]}


def table(title, unit, columns, *rows):
    return {"type": "table", "title": title, "unit": unit, "columns": columns,
            "rows": [{"label": label, "values": values} for label, values in rows]}


def mixed(title, *parts):
    return {"type": "mixed", "title": title, "parts": list(parts)}


NEW = [
    # ---- below 4.0: one bar chart or a small table, 3-4 values, an obvious pattern
    ("w1_b0_sports", "B0", "QT_W1_BAR", "TOPIC_HEALTH",
     "The bar chart below shows the favourite sports of 100 students at one school.",
     bar("Favourite sports of 100 students", "students", ["Football", "Swimming", "Basketball", "Tennis"],
         ("Students", [40, 25, 20, 15]))),
    ("w1_b0_bus_ticket", "B0", "QT_W1_TABLE", "TOPIC_SOCIETY",
     "The table below shows the price of a bus ticket in one city in 2000, 2010 and 2020.",
     table("Price of a bus ticket", "US dollars", ["Price"],
           ("2000", [1.0]), ("2010", [1.5]), ("2020", [2.5]))),
    ("w1_b0_tv_hours", "B0", "QT_W1_BAR", "TOPIC_TECHNOLOGY",
     "The bar chart below shows how many hours of television people of different ages watch every day.",
     bar("Hours of television watched per day", "hours", ["Children", "Teenagers", "Adults", "Over 65"],
         ("Hours per day", [2, 3, 4, 5]))),

    # ---- 4.0-5.0: one line or one pie, 5-8 values
    ("w1_b1_museum", "B1", "QT_W1_LINE", "TOPIC_GLOBALISATION",
     "The line graph below shows the number of visitors to a city museum between 2015 and 2022.",
     line("Visitors to a city museum", "thousands", ["2015", "2016", "2017", "2018", "2019", "2020", "2021",
                                                    "2022"],
          ("Visitors", [50, 55, 62, 70, 74, 30, 45, 80]))),
    ("w1_b1_family_budget", "B1", "QT_W1_PIE", "TOPIC_SOCIETY",
     "The pie chart below shows how an average family in one country spends its monthly income.",
     pie("Monthly spending of an average family",
         ("Monthly income", [("Rent", 35), ("Food", 25), ("Transport", 15), ("Savings", 10),
                             ("Entertainment", 10), ("Other", 5)]))),
    ("w1_b1_electricity", "B1", "QT_W1_LINE", "TOPIC_ENVIRONMENT",
     "The line graph below shows the amount of electricity used by one household from January to June.",
     line("Electricity used by one household", "kWh", ["Jan", "Feb", "Mar", "Apr", "May", "Jun"],
          ("Electricity", [420, 390, 330, 280, 300, 410]))),

    # ---- 5.5-6.0: two or more series to compare, 9-16 values
    ("w1_b2_commute", "B2", "QT_W1_LINE", "TOPIC_ENVIRONMENT",
     "The line graph below shows the percentage of workers in one city who travelled to work by car and by "
     "public transport between 2000 and 2020.",
     line("How workers travelled to work", "%", ["2000", "2005", "2010", "2015", "2020"],
          ("Car", [62, 58, 51, 45, 38]), ("Public transport", [25, 29, 36, 41, 47]))),
    ("w1_b2_women_jobs", "B2", "QT_W1_BAR", "TOPIC_WORK",
     "The bar chart below shows the percentage of women working in five professions in one country in 2000 "
     "and 2020.",
     bar("Women in five professions", "%", ["Teaching", "Nursing", "Engineering", "IT", "Law"],
         ("2000", [68, 90, 9, 18, 35]), ("2020", [72, 86, 21, 31, 52]))),
    ("w1_b2_online_courses", "B2", "QT_W1_TABLE", "TOPIC_EDUCATION",
     "The table below shows the number of students taking online courses in five subjects at a university in "
     "2015 and 2023.",
     table("Students taking online courses", "students", ["2015", "2023"],
           ("Business", [1200, 3400]), ("Computing", [900, 3900]), ("Languages", [600, 1100]),
           ("Engineering", [400, 650]), ("Art and design", [300, 280]))),

    # ---- 6.5-7.0: a process, a map, or two charts together
    ("w1_b3_paper", "B3", "QT_W1_PROCESS", "TOPIC_ENVIRONMENT",
     "The diagram below shows how recycled paper is produced.",
     {"type": "process", "title": "How recycled paper is produced",
      "steps": ["Used paper is collected from homes and offices",
                "It is sorted by grade at a recycling centre",
                "The paper is mixed with water and chemicals to make pulp",
                "The pulp is cleaned to remove ink, glue and plastic",
                "It is bleached and passed through rollers",
                "The sheets are dried with hot air",
                "Rolls of recycled paper are cut and sent to shops"]}),
    ("w1_b3_town_centre", "B3", "QT_W1_MAP", "TOPIC_SOCIETY",
     "The maps below show the centre of a small town in 1995 and today.",
     {"type": "map", "title": "Town centre in 1995 and today",
      "maps": [{"label": "1995",
                "features": ["Main road runs east to west through the centre", "Car park in the north-west",
                             "Row of small shops on the south side of the main road", "Bus station in the east",
                             "Park with a pond in the south-east"]},
               {"label": "Today",
                "features": ["Main road is now a pedestrian street", "Car park replaced by a shopping centre",
                             "Small shops replaced by cafés and restaurants",
                             "Bus station moved to the north of the town",
                             "Park is smaller; a block of flats is built on its western part",
                             "New cycle path along the southern edge"]}]}),
    ("w1_b3_internet", "B3", "QT_W1_MIXED", "TOPIC_TECHNOLOGY",
     "The line graph below shows the percentage of adults using the internet in one country between 2000 and "
     "2020, and the pie chart shows what they used it for most in 2020.",
     mixed("Internet use in one country",
           line("Adults using the internet", "%", ["2000", "2005", "2010", "2015", "2020"],
                ("Adults", [18, 39, 61, 79, 92])),
           pie("Main use of the internet in 2020",
               ("2020", [("Social media", 34), ("Shopping", 22), ("News", 18), ("Work and study", 16),
                         ("Other", 10)])))),

    # ---- 7.5+: several series with close values, crossings and an exception
    ("w1_b4_life_expectancy", "B4", "QT_W1_LINE", "TOPIC_HEALTH",
     "The line graph below shows life expectancy at birth in four countries between 1980 and 2020.",
     line("Life expectancy at birth", "years", ["1980", "1990", "2000", "2010", "2020"],
          ("Country A", [74.1, 75.6, 77.2, 79.0, 79.4]), ("Country B", [69.8, 72.9, 76.0, 78.6, 80.1]),
          ("Country C", [62.4, 65.1, 68.9, 72.8, 74.9]), ("Country D", [71.5, 71.2, 70.8, 73.9, 76.2]))),
    ("w1_b4_household_spending", "B4", "QT_W1_MIXED", "TOPIC_SOCIETY",
     "The table below shows the share of household spending on four items in five countries in 2020, and the "
     "bar chart shows the change in spending on housing between 2010 and 2020.",
     mixed("Household spending in five countries",
           table("Share of household spending in 2020", "%", ["Housing", "Food", "Transport", "Leisure"],
                 ("Country A", [31, 14, 12, 10]), ("Country B", [24, 19, 13, 9]), ("Country C", [29, 15, 15, 8]),
                 ("Country D", [22, 27, 10, 6]), ("Country E", [30, 13, 11, 12])),
           bar("Change in spending on housing, 2010-2020", "percentage points",
               ["Country A", "Country B", "Country C", "Country D", "Country E"],
               ("Change", [6, 2, 5, -1, 4])))),
    ("w1_b4_crime", "B4", "QT_W1_MIXED", "TOPIC_CRIME",
     "The bar chart below shows the number of reported crimes of six types in one city in 2010 and 2020, and "
     "the pie chart shows how the crimes reported in 2020 were resolved.",
     mixed("Reported crime in one city",
           bar("Reported crimes by type", "thousands",
               ["Car theft", "Burglary", "Online fraud", "Shoplifting", "Assault", "Vandalism"],
               ("2010", [8.2, 6.9, 1.4, 5.1, 3.3, 4.0]), ("2020", [4.1, 5.2, 7.8, 5.4, 3.1, 2.6])),
           pie("How crimes reported in 2020 were resolved",
               ("2020", [("Offender charged", 23), ("Settled without charge", 19), ("Still investigated", 21),
                         ("Closed without a suspect", 37)])))),
]


def values_of(chart):
    """Number of data values in a chart (steps and map features are not counted)."""
    kind = chart["type"]
    if kind in ("bar", "line"):
        return sum(len(s["values"]) for s in chart["series"])
    if kind == "pie":
        return sum(len(p["slices"]) for p in chart["pies"])
    if kind == "table":
        return sum(len(r["values"]) for r in chart["rows"])
    if kind == "mixed":
        return sum(values_of(p) for p in chart["parts"])
    return 0


def chart_text(chart):
    """The chart written out for the grader, which cannot see the drawing."""
    kind = chart["type"]
    lines = [f"{chart['title']}" + (f" (unit: {chart['unit']})" if chart.get("unit") else "")]
    if kind in ("bar", "line"):
        for s in chart["series"]:
            pairs = ", ".join(f"{c}: {v:g}" for c, v in zip(chart["categories"], s["values"]))
            lines.append(f"- {s['name']}: {pairs}")
    elif kind == "pie":
        for p in chart["pies"]:
            lines.append(f"- {p['label']}: " + ", ".join(f"{s['name']} {s['value']:g}%" for s in p["slices"]))
    elif kind == "table":
        lines.append("Columns: " + ", ".join(chart["columns"]))
        for r in chart["rows"]:
            lines.append(f"- {r['label']}: " + ", ".join(f"{c} {v:g}" for c, v in zip(chart["columns"], r["values"])))
    elif kind == "process":
        lines += [f"{i}. {s}" for i, s in enumerate(chart["steps"], 1)]
    elif kind == "map":
        for m in chart["maps"]:
            lines.append(f"{m['label']}:")
            lines += [f"- {f}" for f in m["features"]]
    elif kind == "mixed":
        lines = [chart["title"]] + [chart_text(p) for p in chart["parts"]]
    return "\n".join(lines)

TITLES = {
    "w1_b0_sports": "Favourite Sports", "w1_b0_bus_ticket": "Bus Ticket Prices", "w1_b0_tv_hours": "Television by Age",
    "w1_b1_museum": "Museum Visitors", "w1_b1_family_budget": "A Family Budget",
    "w1_b1_electricity": "Household Electricity", "w1_b2_commute": "Travelling to Work",
    "w1_b2_women_jobs": "Women in Five Professions", "w1_b2_online_courses": "Online Courses by Subject",
    "w1_b3_paper": "Recycling Paper", "w1_b3_town_centre": "A Changing Town Centre",
    "w1_b3_internet": "Internet Use", "w1_b4_life_expectancy": "Life Expectancy in Four Countries",
    "w1_b4_household_spending": "Household Spending", "w1_b4_crime": "Reported Crime and Outcomes",
}
