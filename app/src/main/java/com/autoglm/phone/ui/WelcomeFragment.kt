package com.autoglm.phone.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.autoglm.phone.R
import com.google.android.material.bottomnavigation.BottomNavigationView

/**
 * Welcome Fragment - 使用必读页面
 * 显示应用介绍、使用声明、快速开始指南和常见问题
 */
class WelcomeFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        return inflater.inflate(R.layout.fragment_welcome, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // 快速开始 - 折叠/展开
        val quickStartHeader = view.findViewById<LinearLayout>(R.id.quick_start_header)
        val quickStartContent = view.findViewById<TextView>(R.id.quick_start_content)
        val quickStartArrow = view.findViewById<TextView>(R.id.quick_start_arrow)
        
        quickStartHeader.setOnClickListener {
            if (quickStartContent.visibility == View.GONE) {
                quickStartContent.visibility = View.VISIBLE
                quickStartArrow.text = "▲"
            } else {
                quickStartContent.visibility = View.GONE
                quickStartArrow.text = "▼"
            }
        }

        // 常见问题 - 折叠/展开
        val faqHeader = view.findViewById<LinearLayout>(R.id.faq_header)
        val faqContent = view.findViewById<TextView>(R.id.faq_content)
        val faqArrow = view.findViewById<TextView>(R.id.faq_arrow)
        
        faqHeader.setOnClickListener {
            if (faqContent.visibility == View.GONE) {
                faqContent.visibility = View.VISIBLE
                faqArrow.text = "▲"
            } else {
                faqContent.visibility = View.GONE
                faqArrow.text = "▼"
            }
        }

        // "立即去配置"按钮 - 跳转到配置页面
        view.findViewById<Button>(R.id.btn_go_to_config).setOnClickListener {
            // 切换到配置页面（底部导航的第二个 Tab）
            activity?.findViewById<BottomNavigationView>(R.id.bottom_navigation)?.selectedItemId = R.id.nav_config
        }
    }
}
