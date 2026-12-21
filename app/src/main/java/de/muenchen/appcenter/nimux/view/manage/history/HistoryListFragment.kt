package de.muenchen.appcenter.nimux.view.manage.history

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.tabs.TabLayoutMediator
import dagger.hilt.android.AndroidEntryPoint
import de.muenchen.appcenter.nimux.R
import de.muenchen.appcenter.nimux.databinding.FragmentHistoryListBinding
import de.muenchen.appcenter.nimux.repositories.OtherRepository
import de.muenchen.appcenter.nimux.repositories.ProductsRepository
import de.muenchen.appcenter.nimux.repositories.UsersRepository
import javax.inject.Inject

@AndroidEntryPoint
class HistoryListFragment : Fragment() {

    @Inject lateinit var usersRepository: UsersRepository
    @Inject lateinit var productRepository: ProductsRepository
    @Inject lateinit var otherRepository: OtherRepository

    private var _binding : FragmentHistoryListBinding ? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {

        // Inflate the layout for this fragment
        _binding = FragmentHistoryListBinding.inflate(inflater,container,false)
        return binding.root
    }




    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val words = arrayListOf(
            getString(R.string.users_tab_title),
            getString(R.string.products_tab_title),
            getString(R.string.acc_tab_title)
        )
        binding.logPager.adapter = LogPagerAdapter(usersRepository, productRepository, otherRepository, words,findNavController())
        TabLayoutMediator(binding.logTabLayout, binding.logPager){ tab, position ->
            tab.text = words[position]
        }.attach()
    }

}