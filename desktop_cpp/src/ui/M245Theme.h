#pragma once

#include <QString>

namespace m245::theme {

inline QString stylesheet() {
    return QStringLiteral(R"(
        QMainWindow, QWidget#RootCentral {
            background-color: #F6F4EF;
            color: #1C2321;
            font-family: "Segoe UI", "Inter", sans-serif;
            font-size: 13px;
        }
        QFrame#Sidebar {
            background-color: #1F4E46;
            border: none;
        }
        QLabel#BrandTitle {
            color: #FFFFFF;
            font-size: 18px;
            font-weight: 700;
        }
        QLabel#BrandSubtitle {
            color: #D7ECE5;
            font-size: 11px;
        }
        QPushButton.NavButton {
            background-color: transparent;
            color: #E4F2ED;
            text-align: left;
            padding: 10px 14px;
            border-radius: 8px;
            font-weight: 600;
            border: none;
        }
        QPushButton.NavButton:hover {
            background-color: rgba(255, 255, 255, 0.12);
        }
        QPushButton.NavButton[active="true"] {
            background-color: #F6F4EF;
            color: #1F4E46;
        }
        QFrame#TopBar, QFrame#FilterCard {
            background-color: #FFFDF9;
            border: 1px solid #E2DCD0;
            border-radius: 12px;
        }
        QFrame.KpiCard {
            background-color: #FFFDF9;
            border: 1px solid #E2DCD0;
            border-radius: 10px;
        }
        QLabel.KpiLabel {
            color: #5E6A65;
            font-size: 11px;
            font-weight: 600;
        }
        QLabel.KpiValue {
            color: #1F4E46;
            font-family: "Consolas", "Cascadia Mono", monospace;
            font-size: 18px;
            font-weight: 700;
        }
        QPushButton.PrimaryBtn {
            background-color: #1F4E46;
            color: #FFFFFF;
            border: none;
            border-radius: 8px;
            padding: 8px 14px;
            font-weight: 600;
        }
        QPushButton.PrimaryBtn:hover {
            background-color: #173C36;
        }
        QPushButton.SecondaryBtn {
            background-color: #EFEAE0;
            color: #1F4E46;
            border: 1px solid #D5CEC0;
            border-radius: 8px;
            padding: 7px 12px;
            font-weight: 600;
        }
        QPushButton.SecondaryBtn:hover {
            background-color: #E5DEC9;
        }
        QComboBox, QLineEdit {
            background-color: #FFFDF9;
            border: 1px solid #CFC8B9;
            border-radius: 7px;
            padding: 6px 10px;
            color: #1C2321;
        }
        QTableWidget {
            background-color: #FFFDF9;
            alternate-background-color: #F8F5EE;
            gridline-color: #DDD6C8;
            border: 1px solid #D4CCB9;
            border-radius: 10px;
            selection-background-color: #D7ECE5;
            selection-color: #1C2321;
        }
        QHeaderView::section {
            background-color: #1F4E46;
            color: #FFFFFF;
            font-weight: 700;
            padding: 8px 10px;
            border: none;
            border-right: 1px solid rgba(255, 255, 255, 0.22);
        }
        QStatusBar {
            background-color: #EFEAE0;
            color: #495752;
            border-top: 1px solid #DDD6C8;
        }
    )");
}

} // namespace m245::theme
